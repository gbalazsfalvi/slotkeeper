FROM eclipse-temurin:21-jre-noble@sha256:0d57a8e90c2bb844c5a8e1b2b71e11eff06dad7edcfd803cd21ed4ae203b2515 AS runtime
FROM python:3.13-slim@sha256:168d3a5d10f2152f8e8d77b6843ac82c22a846cfefeef7afdf9aa630404e82a7
WORKDIR /opt/analysis
ENV OPENBLAS_NUM_THREADS=1 OMP_NUM_THREADS=1 PYTHONDONTWRITEBYTECODE=1
COPY intelligence/requirements.txt .
RUN pip install --no-cache-dir --only-binary=:all: -r requirements.txt
COPY --from=runtime /opt/java/openjdk /opt/java/openjdk
ENV PATH="/opt/java/openjdk/bin:${PATH}"
COPY analytics/build/libs/analytics-0.1.0.jar analytics.jar
COPY intelligence/*.py ./
USER 10001:10001
ENTRYPOINT ["python","-u","experiment.py"]
