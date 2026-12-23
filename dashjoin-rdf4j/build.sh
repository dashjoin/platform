#!/bin/sh
# Builds dashjoin/rdf4j for amd64 and arm64 and publishes it to Docker Hub
# (as the given version and latest). Requires docker login.
#
# usage: ./build.sh 7.2.1
set -e
VERSION=${1:?usage: ./build.sh <version>}
cd "$(dirname "$0")"

# make sure dashjoin-core and dashjoin-sdk are built
(cd .. && mvn install -Denforcer.skip -pl dashjoin-core,dashjoin-sdk -am)
mvn clean install -Denforcer.skip

docker buildx build --platform linux/amd64,linux/arm64 \
  -t dashjoin/rdf4j:$VERSION -t dashjoin/rdf4j:latest --push .
