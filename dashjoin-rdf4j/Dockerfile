####
# Runs the RDF4J database driver as its own container (see README.md)
#
# Before building the container image run:
#
# mvn install -Denforcer.skip
#
# Then, build the image with:
#
# docker build -t dashjoin/rdf4j .
#
# Then run the container using:
#
# docker run -i --rm -p 8082:8082 dashjoin/rdf4j
#
# JVM options can be added using the environment variable JAVA_OPTS_APPEND, e.g. to debug:
#
# docker run -i --rm -p 8082:8082 -p 5005:5005 -e JAVA_OPTS_APPEND="-agentlib:jdwp=transport=dt_socket,server=y,suspend=n,address=*:5005" dashjoin/rdf4j
###
# same base image as dashjoin/platform
FROM eclipse-temurin:25-jre-ubi10-minimal

ENV LANGUAGE='en_US:en'

# We make four distinct layers so if there are application changes the library layers can be re-used
COPY target/quarkus-app/lib/ /deployments/lib/
COPY target/quarkus-app/*.jar /deployments/
COPY target/quarkus-app/app/ /deployments/app/
COPY target/quarkus-app/quarkus/ /deployments/quarkus/

# Owned by the user so that a local RDF store (dashjoin.database.folder) can be created in it.
# Mount a volume at /deployments/store to keep the data
RUN mkdir /deployments/store && chown 1001:1001 /deployments /deployments/store
WORKDIR /deployments

EXPOSE 8082
USER 1001:1001

ENTRYPOINT [ "sh", "-c", "exec java -XX:MaxRAMPercentage=80 -Dquarkus.http.host=0.0.0.0 -Djava.util.logging.manager=org.jboss.logmanager.LogManager $JAVA_OPTS_APPEND -jar quarkus-run.jar" ]
