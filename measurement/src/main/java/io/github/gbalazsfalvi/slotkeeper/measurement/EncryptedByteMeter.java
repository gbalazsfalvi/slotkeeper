package io.github.gbalazsfalvi.slotkeeper.measurement;

import java.io.*;
import java.net.*;
import java.util.Set;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;

/** Bounded opaque loopback TCP bridge: TLS endpoints still authenticate each other end to end. */
final class EncryptedByteMeter implements AutoCloseable {
  private final ServerSocket listener;
  private final int upstreamPort;
  private final ExecutorService tasks = Executors.newVirtualThreadPerTaskExecutor();
  private final Semaphore capacity = new Semaphore(16);
  private final Set<Socket> sockets = ConcurrentHashMap.newKeySet();
  private final AtomicBoolean closed = new AtomicBoolean();
  private final AtomicLong upstreamBytes = new AtomicLong(),
      downstreamBytes = new AtomicLong(),
      rejected = new AtomicLong();

  EncryptedByteMeter(int upstreamPort) throws IOException {
    if (upstreamPort < 1024 || upstreamPort > 65535)
      throw new IllegalArgumentException("Invalid owned upstream.");
    this.upstreamPort = upstreamPort;
    listener = new ServerSocket(0, 16, InetAddress.getByName("127.0.0.1"));
    tasks.submit(this::accept);
  }

  int port() {
    return listener.getLocalPort();
  }

  Totals snapshot() {
    return new Totals(upstreamBytes.get(), downstreamBytes.get(), rejected.get());
  }

  private void accept() {
    while (!closed.get()) {
      try {
        Socket downstream = listener.accept();
        sockets.add(downstream);
        if (!capacity.tryAcquire()) {
          rejected.incrementAndGet();
          close(downstream);
          continue;
        }
        try {
          tasks.submit(() -> connect(downstream));
        } catch (RejectedExecutionException stopping) {
          close(downstream);
          capacity.release();
        }
      } catch (IOException stopped) {
        if (!closed.get()) rejected.incrementAndGet();
      }
    }
  }

  private void connect(Socket downstream) {
    Socket upstream = new Socket();
    sockets.add(downstream);
    sockets.add(upstream);
    try {
      upstream.connect(new InetSocketAddress("127.0.0.1", upstreamPort), 1000);
      upstream.setSoTimeout(20000);
      downstream.setSoTimeout(20000);
      var remaining = new AtomicInteger(2);
      tasks.submit(() -> pump(downstream, upstream, upstreamBytes, remaining));
      tasks.submit(() -> pump(upstream, downstream, downstreamBytes, remaining));
    } catch (IOException unavailable) {
      rejected.incrementAndGet();
      close(downstream);
      close(upstream);
      capacity.release();
    }
  }

  private void pump(Socket from, Socket to, AtomicLong counter, AtomicInteger remaining) {
    try {
      byte[] buffer = new byte[8192];
      int read;
      while ((read = from.getInputStream().read(buffer)) != -1) {
        counter.addAndGet(read);
        to.getOutputStream().write(buffer, 0, read);
        to.getOutputStream().flush();
      }
      try {
        to.shutdownOutput();
      } catch (IOException ignored) {
        /* Peer may already be closed. */
      }
    } catch (IOException unavailable) {
      /* Connection termination is reflected in HTTP outcomes, not payload-bearing logs. */
    } finally {
      if (remaining.decrementAndGet() == 0) {
        close(from);
        close(to);
        capacity.release();
      }
    }
  }

  private void close(Socket socket) {
    sockets.remove(socket);
    try {
      socket.close();
    } catch (IOException ignored) {
      /* Owned shutdown is best effort. */
    }
  }

  @Override
  public void close() {
    if (closed.compareAndSet(false, true)) {
      try {
        listener.close();
      } catch (IOException ignored) {
        /* Already closed. */
      }
      for (Socket socket : sockets) close(socket);
      tasks.shutdownNow();
    }
  }

  record Totals(long upstreamBytes, long downstreamBytes, long refusedConnections) {
    Totals minus(Totals before) {
      return new Totals(
          upstreamBytes - before.upstreamBytes,
          downstreamBytes - before.downstreamBytes,
          refusedConnections - before.refusedConnections);
    }
  }
}
