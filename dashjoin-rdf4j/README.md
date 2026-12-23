# RDF4J Database Driver

The RDF4J database driver is built using the [Dashjoin SDK](https://github.com/dashjoin/platform/tree/master/dashjoin-sdk) 
which allows running it in its own container.

Run:

```
docker run --name rdf4j -p 8082:8082 dashjoin/rdf4j
```

Or, if you're building locally (requires Java 25), install the modules the driver depends on once and start the process from this folder:

```
(cd .. && mvn install -DskipTests -Denforcer.skip -pl dashjoin-core,dashjoin-sdk -am)
mvn compile quarkus:dev -Denforcer.skip -Ddebug=5006
```

Test:

```
http://localhost:8082/swagger-ui/
```

To start the main system:

```
docker run --name dashjoin -p 8080:8080 -e DJ_ADMIN_PASS=djdjdj dashjoin/platform
```

Login using admin / djdjdj

```
http://localhost:8080/
```

On the main system, use this database config (http://localhost:8080/table/config/dj-database) to access the remote container (use url http://localhost:8082/database if you're not using docker).
On Linux, add `--add-host=host.docker.internal:host-gateway` to the docker command that starts the main system:

```
{
    "djClassName": "org.dashjoin.service.RemoteDatabase",
    "ID": "dj/rdf4j",
    "url": "http://host.docker.internal:8082/database",
    "name": "rdf4j"
}
```

By default, the container can be used without a password. To protect it, set a username and password and enter the same values in the database config
of the main system. These are independent of dashjoin.database.username and dashjoin.database.password below, which the driver uses to log into the RDF database:

```
docker run --name rdf4j -p 8082:8082 -e DASHJOIN_SDK_USERNAME=dashjoin -e DASHJOIN_SDK_PASSWORD=... dashjoin/rdf4j
```

By default, the container uses an in memory database that is bootstrapped with this [dataset](https://www.dbis.informatik.uni-goettingen.de/Mondial/#LOD).
The RDF database can be configured via the following Quarkus config options. For a container, set them as environment variables, e.g. DASHJOIN_DATABASE_MODE for dashjoin.database.mode:

* dashjoin.database.mode
    * memory: uses a nonpersistent memory database. Changes are lost when the driver or the main system restarts
    * local: uses a local RDF database (RDF4J native store)
    * sesame: uses a repository on an RDF4J (formerly Sesame) server
    * client: uses a SPARQL endpoint. Blank nodes are listed without an ID and cannot be opened. In all modes, links to blank nodes are not shown in a record
* dashjoin.database.folder: determines the path where the local RDF database is stored
* dashjoin.database.endpoint: the endpoint for the modes sesame and client
* dashjoin.database.username: the username for the modes sesame and client
* dashjoin.database.password: the password for the modes sesame and client
* dashjoin.database.datasets: comma separated list of resources to load into the memory database: URLs or files in the upload folder, e.g. upload/my.ttl
* dashjoin.database.ontologies: optional list of resources that define the ontology completely. By default, the ontology is read from the database, see [Ontology](#ontology)
* dashjoin.database.hints: optional list of resources that add to the ontology in the database or correct it
* dashjoin.database.language: optional language, e.g. en. New string values are tagged with it, and it is preferred when a property has values in several languages
* dashjoin.database.namespaces: optional list of namespaces used to shorten class URIs, e.g. ex=http://example.org/,foaf=http://xmlns.com/foaf/0.1/

For instance, this uses a local RDF store that is empty at first. The volume keeps the data if the container is replaced:

```
docker run --name rdf4j -p 8082:8082 -v rdf4j:/deployments/store -e DASHJOIN_DATABASE_MODE=local -e DASHJOIN_DATABASE_FOLDER=store dashjoin/rdf4j
```

This loads the file my.ttl from the current folder into the memory database:

```
docker run --name rdf4j -p 8082:8082 -v "$PWD":/deployments/upload -e DASHJOIN_DATABASE_DATASETS=upload/my.ttl dashjoin/rdf4j
```

## Ontology

Classes become tables and properties become columns. There are three ways to define them:

1. **From the database** (default): the driver reads the classes (`owl:Class`, `rdfs:Class`, `rdfs:subClassOf`) and properties
(`rdfs:domain`, `rdfs:range`) in the database. Columns are inherited from the superclasses.
In addition, up to 100 records per class are inspected to find the columns that are missing in the ontology and to detect whether a column has a single value or is a list.
2. **From the database with hints**: `dashjoin.database.hints` lists RDF files or URLs with additional statements.
They are not written to the database. A label, range, or cardinality in the hints replaces the one in the database, everything else is added.
3. **From a file**: `dashjoin.database.ontologies` lists RDF files or URLs that define all tables and columns. The ontology and the records in the database are not inspected.

This is an example for hints:

```
@prefix ex:   <http://example.org/> .
@prefix owl:  <http://www.w3.org/2002/07/owl#> .
@prefix rdfs: <http://www.w3.org/2000/01/rdf-schema#> .
@prefix xsd:  <http://www.w3.org/2001/XMLSchema#> .

ex:Person rdfs:label "People" .                  # table title
ex:isbn   a owl:FunctionalProperty .             # single value (or owl:maxCardinality 1)
ex:author owl:maxCardinality 100 .               # list (any number greater than 1)
ex:name   rdfs:subPropertyOf rdfs:label .        # use as the record label
ex:age    rdfs:domain ex:Person ; rdfs:range xsd:integer .   # additional column
```

```
docker run --name rdf4j -p 8082:8082 -v "$PWD":/deployments/upload -e DASHJOIN_DATABASE_HINTS=upload/hints.ttl ... dashjoin/rdf4j
```

If neither the ontology nor the hints define the cardinality, the inspected records decide: a column has a single value if no record has several values.
Links to classes that are not a table are shown as a plain URI.

Values are written with the datatype of the column: the `rdfs:range` in the ontology or the hints, else the one found in the records, e.g. `xsd:date` or `xsd:decimal`.
A value that is not valid for this datatype is rejected. Dates are not converted to the time zone of the server.

If the records of a class cannot be inspected, e.g. because the query takes too long, the driver logs a warning and uses the ontology and the hints only.
Columns the ontology does not define are missing in this case, and those without a cardinality are lists. Use hints to complete the ontology, for instance with the record label:

```
rdfs:label rdfs:domain ex:Person, ex:Book ; rdfs:range xsd:string ; owl:maxCardinality 1 .
```

## Labels

The driver maps `rdfs:label` to the table's record label (dj-label). If a class has no `rdfs:label`, `skos:prefLabel` or another
property that the ontology defines as `rdfs:subPropertyOf rdfs:label` is used. Otherwise, records are shown by their URI.
As with any other database, the label can be changed in the table metadata.

If a property has one value per language, the value in `dashjoin.database.language` is shown, else the one without a language, else any other.
Changing the value keeps the other translations.

Classes are shown by their `rdfs:label` (the table title). If there is none, `prefix:name` is shown, for instance `foaf:Person`.
The prefixes come from `dashjoin.database.namespaces`, the data (`@prefix`), and a list of common namespaces.
If you see a full URI, neither a label nor a prefix is defined.
Properties are shown by their `rdfs:label` (the column title), else by their local name.
