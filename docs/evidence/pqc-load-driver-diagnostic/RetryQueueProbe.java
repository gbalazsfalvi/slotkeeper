package io.github.gbalazsfalvi.slotkeeper.measurement;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.net.*;
import java.net.http.HttpClient;
import java.nio.charset.StandardCharsets;
import java.time.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
import tools.jackson.databind.json.JsonMapper;

/** Owned real-HTTP diagnostic, not product or acceptance evidence. */
public final class RetryQueueProbe {
  private static final UUID QUIET = UUID.fromString("00000000-0000-0000-0000-000000000001");
  private static final UUID PRESSURE = UUID.fromString("00000000-0000-0000-0000-000000000002");
  private static final UUID ROOM = UUID.fromString("00000000-0000-0000-0000-000000000003");
  private static final AtomicBoolean loaded = new AtomicBoolean();
  private static final AtomicLong quietReceived = new AtomicLong();

  public static void main(String[] arguments) throws Exception {
    var server = HttpServer.create(new InetSocketAddress("127.0.0.1",0),32);
    var handlers = Executors.newFixedThreadPool(20);
    server.setExecutor(handlers);
    server.createContext("/",RetryQueueProbe::respond);
    server.start();
    var threadNumber = new AtomicInteger();
    var workers = new ThreadPoolExecutor(16,16,0,TimeUnit.MILLISECONDS,
        new ArrayBlockingQueue<>(512), runnable -> {
          Thread thread = new Thread(runnable,"retry-queue-probe-"+threadNumber.incrementAndGet());
          thread.setDaemon(true);return thread;
        });
    workers.prestartAllCoreThreads();
    try (var http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(2)).build()) {
      var quiet = new BrowserActor(http,server.getAddress().getPort(),"synthetic=quiet");
      var pressure = new BrowserActor(http,server.getAddress().getPort(),"synthetic=pressure");
      var quietIntent = new WorkloadIntent(0,QUIET,ROOM,Instant.now().plusSeconds(86400),"probe-quiet");
      var control = quiet.hold(quietIntent,System.nanoTime(),5000,new Random(17));
      if (!control.successful()) throw new IllegalStateException("The isolated quiet positive control did not succeed.");
      loaded.set(true);
      long begins=System.nanoTime()+TimeUnit.MILLISECONDS.toNanos(100);
      var pressureFutures=new ArrayList<Future<RequestSample>>();
      for(int index=0;index<16;index++) {
        int actor=index;
        long offered=begins+TimeUnit.MILLISECONDS.toNanos(index*20L);
        var intent=new WorkloadIntent(actor,PRESSURE,ROOM,quietIntent.start(),"probe-pressure-"+index);
        pressureFutures.add(workers.submit(() -> {
          long delay=offered-System.nanoTime();if(delay>0)TimeUnit.NANOSECONDS.sleep(delay);
          return pressure.hold(intent,offered,5000,new Random(actor));
        }));
      }
      int sleeping=0;
      long readinessDeadline=begins+TimeUnit.MILLISECONDS.toNanos(900);
      while(System.nanoTime()<readinessDeadline) {
        sleeping=sleepingRetryWorkers();if(sleeping==16)break;Thread.sleep(5);
      }
      if(sleeping!=16)throw new IllegalStateException("No synchronized sixteen-worker retry-sleep observation; retain as diagnostic ERROR.");
      long offered=begins+TimeUnit.MILLISECONDS.toNanos(300);
      var dispatched=new AtomicLong();
      Future<RequestSample> quietFuture=workers.submit(() -> {
        dispatched.set(System.nanoTime());return quiet.hold(quietIntent,offered,5000,new Random(17));
      });
      RequestSample crowded=quietFuture.get(7,TimeUnit.SECONDS);
      for(var future:pressureFutures)future.get(2,TimeUnit.SECONDS);
      var observations=new TreeMap<String,Object>();
      observations.put("scope","Controlled owned HTTP diagnostic using the actual BrowserActor binary and the existing sixteen-worker/512-queue execution pattern. Not native product, PostgreSQL, acceptance or unique historical causation evidence.");
      observations.put("control",control);observations.put("queuedQuiet",crowded);
      observations.put("sleepingRetryWorkersAtSubmission",sleeping);
      observations.put("quietDispatchLatenessMillis",(dispatched.get()-offered)/1e6);
      observations.put("quietHttpArrivalLatenessMillis",quietReceived.get()==0?null:(quietReceived.get()-offered)/1e6);
      observations.put("offeredDeadlineMillis",5000);observations.put("attemptTimeoutMillis",2000);
      observations.put("pressureRetryAfterSeconds",1);observations.put("quietHandlerDelayMillis",1800);
      observations.put("outcome",control.successful()&&!crowded.successful()?"OBSERVED_RETRY_SLEEP_HEAD_OF_LINE_BLOCKING":"NOT_REPRODUCED");
      System.out.println(JsonMapper.builder().build().writerWithDefaultPrettyPrinter().writeValueAsString(observations));
    } finally {
      workers.shutdownNow();workers.awaitTermination(5,TimeUnit.SECONDS);
      server.stop(0);handlers.shutdownNow();handlers.awaitTermination(5,TimeUnit.SECONDS);
    }
  }

  private static int sleepingRetryWorkers() {
    int result=0;
    for(var entry:Thread.getAllStackTraces().entrySet()) {
      if(!entry.getKey().getName().startsWith("retry-queue-probe-"))continue;
      boolean actor=false,sleep=false;
      for(var frame:entry.getValue()) {
        actor|=frame.getClassName().equals(BrowserActor.class.getName())&&frame.getMethodName().equals("hold");
        sleep|=frame.getClassName().equals("java.lang.Thread")&&frame.getMethodName().startsWith("sleep");
      }
      if(actor&&sleep)result++;
    }
    return result;
  }

  private static void respond(HttpExchange exchange) {
    try {
      if(exchange.getRequestBody().readAllBytes().length>4096)throw new IllegalStateException("Owned probe request exceeded its bound.");
      String path=exchange.getRequestURI().getPath();
      int status=200;String body;
      if(path.equals("/api/csrf"))body="{\"headerName\":\"X-CSRF-TOKEN\",\"token\":\"synthetic-probe\"}";
      else if(path.equals("/api/session"))body="{\"authenticated\":true}";
      else if(path.contains(QUIET.toString())) {
        if(loaded.get())quietReceived.set(System.nanoTime());
        Thread.sleep(1800);status=201;body="{\"id\":\"00000000-0000-0000-0000-000000000004\"}";
      } else {
        status=503;exchange.getResponseHeaders().set("Retry-After","1");body="{\"code\":\"RESOURCE_BUSY\"}";
      }
      byte[] bytes=body.getBytes(StandardCharsets.UTF_8);
      exchange.getResponseHeaders().set("Content-Type","application/json");
      exchange.sendResponseHeaders(status,bytes.length);
      try(var stream=exchange.getResponseBody()){stream.write(bytes);}
    } catch(InterruptedException interrupted) {
      Thread.currentThread().interrupt();
    } catch(java.io.IOException expectedCanceledProbe) {
      // A timed-out owned client deliberately cancels its late response.
    } finally {exchange.close();}
  }
}
