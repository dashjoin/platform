# Installation

## Platform as a Service

Dashjoin offers a fully managed Platform as a Service available at <https://dashjoin.com/#getstarted>.

## Download and local setup

Installers and binaries for Windows, MacOS, and Linux are available at <https://download.dashjoin.com/>

Important: These binaries run Dashjoin as a developer application, [not as a service.](#run-local-dashjoin-installation-as-service)

- windows/dashjoin-exe.zip

Portable Dashjoin Platform Executable including Java Runtime.
Unzip and start dashjoin.exe in a command prompt.

- windows/dashjoin-version.msi

Dashjoin Windows Installer.

Same contents as windows/dashjoin-exe.zip plus start menu icon.

- macos/dashjoin-exe.zip

Portable Dashjoin Platform Executable including Runtime.

Unzip and start ```MacOS/Dashjoin``` in a command prompt 

Note: if you get an error saying "This Application is broken", [Apple Quarantine](https://developer.apple.com/forums/thread/666452#answers-list) needs to be cleared with this command:
```
xattr -cr Contents
```

- macos/Dashjoin-version.dmg

Dashjoin MacOS Installer

Note: if you get an error saying "This Application is broken", [Apple Quarantine](https://developer.apple.com/forums/thread/666452#answers-list) needs to be cleared with this command:
```
xattr -cr Dashjoin-*.dmg
```

- linux/dashjoin-exe.zip

Portable Dashjoin Platform Executable including Java Runtime.

Unzip and start ```bin/Dashjoin``` in a command prompt

- linux/dashjoin-version.deb

Dashjoin Linux Installer. Same contents as linux/dashjoin-exe.zip

- dashjoin-jar.zip

Generic Java Archive (JAR) for all platforms

## Creating a local Admin User

After installing Dashjoin, no user is set up in the system (a user can be defined via the environment variables - see below for more information).
To set up the local development admin user, navigate to <http://localhost:8080/setup>.

Choose a name, a username, and the password.

Example: Name `Local Admin`, username `admin`, password `My.secure.pass!`

Note:

this only works the very first time! After a development admin is created, no more local users can be created from the UI.

To change or disable the local user, please edit or delete the files `djroles.properties` and `djusers.properties` in the application root directory. [Here are more details on local users](#local-users)

The Dashjoin authentication is configured to allow log in using social Google or Github accounts, or to allow registration of users by e-mail and password (authentication via e-mail uses the Google Firebase authentication).

[Click here](https://www.youtube.com/watch?v=_xmFRwhbAFA) for a demo video.

## Local users

Local users are maintained in the files `djusers.properties` and `djroles.properties`.

As the purpose for local users is for setup + dev, there is no management UI.
To create / update users, or change the pwd, the corresponding entries have to be changed there.

Passwords need to be [specified as hash of](#how-to-calculate-the-password-hash)
`username:Dashjoin:password`

Follow these steps to add/change a local user:
### 1. Add the user's password to `djusers.properties`

Important - hash the password salted with username + realm "Dashjoin":
For user "myuser" and password "mypass", need hash of `myuser:Dashjoin:mypass`

For this example the result is `a3f1c2e80af79503cef46f9e198919d3` (see [how to calculate below](#how-to-calculate-the-password-hash))

So we need to add this line to `djusers.properties`:
```
myuser=a3f1c2e80af79503cef46f9e198919d3
```

### 2. Add the user's role(s) to `djroles.properties`
To give "myuser" the "authenticated" role, add this line to `djroles.properties`:
```
myuser=authenticated
```
Multiple roles can be added with comma separation

### How to calculate the password hash

* Linux/MacOS:
```
echo -n "myuser:Dashjoin:mypass" | md5sum -
```

* Windows:
```
powershell Write-Host -NoNewline "myuser:Dashjoin:mypass" >temp.txt
powershell (Get-FileHash -algorithm md5 temp.txt).Hash.ToLower()
del temp.txt
```
need to store the string in a file temp.txt first (please delete after). Make sure there are no additional spaces and newlines

* Online:

For test/dev purposes you can also use an online service like <https://emn178.github.io/online-tools/md5.html>

Note this might be insecure if the online service stores or re-publishes the entered strings!

## Opening the Dashjoin application

To access the application, navigate to <http://localhost:8080>

## Docker

This is the easiest and recommended way to run Dashjoin as a production service.
The official container image ```dashjoin/platform``` is hosted on [dockerhub](https://hub.docker.com/r/dashjoin/platform)

```bash
docker pull dashjoin/platform
docker run -p 8080:8080 dashjoin/platform
```

Point your browser to <http://localhost:8080>.

If you would like to make the registered databases and credentials persistent, you can mount the "model" folder:

```bash
docker run -p 8080:8080 -v PERSISTENT_FOLDER:/deployments/model dashjoin/platform
```

## Docker Compose

If you plan to use AI features, we recommend running the following containers orchestrated by Docker compose:

* Platform: the main Dashjoin Platform
* AIA: the AI Assistant
* MCP-Proxy: Allows installing MCP tools to be used by AI Assistant
* Postgres: the pgvector database for both platform and AIA

First, clone the GitHub repository to get access to the environment:

```
git clone https://github.com/dashjoin/docker-compose
cd docker-compose
```

### Configuring your Settings

If you are running ollama (http://host.docker.internal:11434) locally, you are good to go.
If you want to use an external AI service, please enter your API key in the .env file.

The files [mcp-proxy-config.json](https://github.com/dashjoin/docker-compose/blob/main/config-docker/mcp-proxy-config.json) and [settings.yml](https://github.com/dashjoin/docker-compose/blob/main/config-docker/settings.yml) contain the default setup for your AI models and MCP servers. Usually, there is no need to make changes here. 

### Starting

To start, stop, and delete the setup, run these commands:

```
# start containers
docker compose up

# stop containers
docker compose stop

# delete containers
docker compose down
```

### Volumes

In your working directory, you will find a folder called "volumes". It contains the persistent volumes for the dashjoin and aia containers.
The postgres container keeps its data in the named Docker volume "postgres" (see docker volume ls).
Note that the data is retained even after "docker compose down" is run. However, "docker compose down -v" deletes the postgres volume.

### Docker MCP

You can run MCP servers installed in the MCP toolkit in docker desktop. To expose them to clients, run this command:

```
source .env
export MCP_GATEWAY_AUTH_TOKEN=${MCP_GATEWAY_AUTH_TOKEN}
docker mcp gateway run --transport=http
```

## Kubernetes

Please contact us if you are running a Kubernetes cluster and deploy workloads via helm charts.

## Run local Dashjoin installation as service

If you have installed Dashjoin locally and want to run the application as a service,
here are links on how to set up the service (not supported for production):

- [Windows](https://download.dashjoin.com/dashjoin/support/windows/)
- [Linux](https://automationrhapsody.com/install-java-application-linux-service/) (link to external site)

## Environment

Dashjoin uses the [Quarkus configuration framework](https://quarkus.io/guides/config-reference).
A Dashjoin instance can be configured using the following environment variables:

* DJ_ADMIN_USER: admin user name (defaults to "admin")
* DJ_ADMIN_PASS: admin password (default is blank)
* DJ_ADMIN_ROLES: initial admin roles (defaults to the "admin" role)
* DASHJOIN_HOME: defines the dashjoin working directory (defaults to /deployments/model when using docker or the directory where the platform was launched). If you are using a platform executable or installer version, the working directory is set to userhome/.dashjoin and cannot be modified
* DASHJOIN_APPURL: optional git url where an app is cloned / pulled from (branches can be specified by appending #branchname)
* DASHJOIN_GIT_USER / DASHJOIN_GIT_TOKEN: optional git credentials used to clone / pull / push the DASHJOIN_APPURL repository (do not put credentials into DASHJOIN_APPURL itself)
* DASHJOIN_GIT_PULL: set to false to disable the git pull of the DASHJOIN_APPURL repository on startup (defaults to true; the initial clone into an empty folder is always performed)
* DJ_SID: optional master key used to encrypt credentials (overrides the contents of the file model/.secrets.id)
* DJ_SID_FILE: optional path of the file containing the master key (defaults to model/.secrets.id)
* DASHJOIN_WEBDAV_ENABLED: turn WebDAV on / off (defaults to false; required for the upload widget). WebDAV is also enabled when DASHJOIN_DEVMODE=true.
* DASHJOIN_WEBDAV_ROLES: comma-separated roles with full WebDAV access (defaults to "admin")
* DASHJOIN_WEBDAV_READONLY_ROLES: comma-separated roles granted access only to GET, HEAD, OPTIONS, and PROPFIND (defaults to none). Any matching role in DASHJOIN_WEBDAV_ROLES takes precedence.
* DASHJOIN_WEBDAV_ROOTS: comma-separated top-level folders accessible through WebDAV, relative to DASHJOIN_HOME (defaults to "upload"). Set to "." to expose the entire home directory. Applies to all WebDAV roles, including admins.
* DASHJOIN_ONSTART: If a on-start expression is defined (see system configuration), this expression gets passed the string value {"onStart": VALUE}
* DASHJOIN_WEBROOT: path to an app instance's folder, whose assets subfolder overrides the app's assets (prepend DASHJOIN_HOME if set)
* DASHJOIN_FUNCTION_STATUS_INTERVAL: minimum time in milliseconds between two progress status writes of a running function to the function catalog (defaults to 10000). Start, end and the final status are always written. Raise it if the app folder is on slow or replicated storage
* QUARKUS_SCHEDULER_START_MODE: must stay "forced" (the default of the platform), since [jobs](developer-reference.md#running-functions-as-jobs) and scheduled functions need the scheduler. Set it in your own application.properties if you build a custom platform

By default, the service will be bound to 0.0.0.0 (all IP addresses) and serve HTTP on port 8080.

For configuring HTTP ports, keystores etc. please refer to the [Quarkus HTTP reference](https://quarkus.io/guides/http-reference).
The following example shows how to change the HTTP port using the windows executable:

```bash
> set QUARKUS_HTTP_PORT=3333
> Dashjoin.exe
```

### WebDAV access

By default, WebDAV access is limited to `/rest/fs/home/upload` and its descendants.
To expose additional folders and grant access to different roles, for example, configure:

```properties
DASHJOIN_WEBDAV_ENABLED=true
DASHJOIN_WEBDAV_ROLES=admin,editor
DASHJOIN_WEBDAV_READONLY_ROLES=viewer
DASHJOIN_WEBDAV_ROOTS=upload,documents
```

In this example, admins and editors can read and write within `upload` and `documents`;
viewers can only read files and browse these folders. A user with both viewer and editor
roles has full access within the configured folders. Users matching neither role list
receive HTTP 403. Setting a custom full-access role list replaces the default `admin`
entry; admins have no implicit bypass.

Whitespace around entries and duplicate/empty entries are ignored. Role names are
case-sensitive. An explicitly empty role list grants no access through that list, and
an explicitly empty `DASHJOIN_WEBDAV_ROOTS` exposes no folders. Root entries must be
top-level folder names or `.`; absolute paths, `..`, path separators, colons, and null
characters are rejected at startup.

To restore access to all home contents, use:

```properties
DASHJOIN_WEBDAV_ROOTS=.
```

The `/rest/fs/home` collection itself remains read-only: it supports `OPTIONS`, `HEAD`,
and `PROPFIND` and lists only accessible children. Folder restrictions apply to both
source and destination of `COPY` and `MOVE`, as well as recursive operations. Requests
outside the configured folders receive HTTP 403. Symbolic links below home are not
accessible, even with `.`; recursive mutations containing them are rejected before
making changes.

## How to enable HTTPS

Note:
in a production environment, very often a global load balancer (or other edge device) that serves HTTPS to the outside and connects
to the Dashjoin service using HTTP is used.

To enable HTTPS for the platform, the certificate file and the key file are required (usually called ```cert.pem``` and ```key.pem```).

Alternatively you can use a Java keystore, and you can also disable HTTP completely. Please refer to the [Quarkus HTTP reference](https://quarkus.io/guides/http-reference) for all configuration options.

Configure the service with the following settings:
```
QUARKUS_HTTP_SSL_CERTIFICATE_FILE=/path/to/cert.pem
QUARKUS_HTTP_SSL_CERTIFICATE_KEY_FILE=/path/to/key.pem
```

By default, the HTTPS port is 8443. To change it use:
```
QUARKUS_HTTP_SSL_PORT=58443
```

### Self-signed certificate

For test + dev, you can create a self-signed certificate with the following command
```
openssl req -newkey rsa:2048 -new -nodes -x509 -days 3650 -keyout key.pem -out cert.pem
```

## Import an SSL certificate to the Java trust store

When accessing a third party system via SSL or HTTPS, the SSL certificate of the destination system needs to be trusted.

In most cases this works "automatically" when the certificate was created such that an already trusted root certificate is already part of the Java trustStore. The trust store contains all major root certificates and is maintained by the Java vendor.

When you encounter an error similar to the following:

```
javax.net.ssl.SSLHandshakeException: PKIX path building failed: sun.security.provider.certpath.
SunCertPathBuilderException: unable to find valid certification path to requested target
```

this means that the SSL certificate of the host being contacted is not trusted, and access was denied.
This means that the certificate is either self-signed (dev or test), or by a root certificate not trusted (for example a corporate internal root certificate).

There are 2 options to solve this situation:

- if the destination host is under your control, create and use a certificate that is trusted

This is usually the preferred method, as it does not require to manually edit the trustStore.

Remember that whenever the SSL certificate needs to be renewed (i.e. after expiry), the error will again show up, and another change to the trustStore is required, and the procedure needs to be repeated!

- import the SSL certificate to the Java trustStore

The import procedure involves several steps.
Please follow this [detailed guide](https://confluence.atlassian.com/kb/how-to-import-a-public-ssl-certificate-into-a-jvm-867025849.html) that shows how to import the certificate to the existing Java trust store called ```cacerts```

Let's call the new trust store including the imported certificate(s) ```my-cacerts```,
now it needs to be made available to the running application in this location:

```<java.home>/lib/security/cacerts```

Note that the Java home is logged upon startup of the platform as ```java.home```, for example:
```
> java.home = /opt/java/openjdk
```

If you have access to the file system of the installed Dashjoin platform, you can replace the file with the new version (copy my-cacerts over cacerts).

In the containerized application, we can mount the file in the cacerts location.
The official container image is based on Eclipse Temurin, where java.home is ```/opt/java/openjdk```.
When using the docker CLI, use a mount option like

``` -v /path/to/my-cacerts:/opt/java/openjdk/lib/security/cacerts ```

A complete Docker command using a customized ```logincfg.json``` and ```my-cacerts``` in the current directory:

```
docker run -p 8080:8080 \
  -v $(pwd)/logincfg.json:/deployments/META-INF/resources/assets/logincfg.json \
  -v $(pwd)/my-cacerts:/opt/java/openjdk/lib/security/cacerts \
  dashjoin/platform:latest
```

## Cross-origin resource sharing (CORS)

CORS is a mechanism that allows restricted resources on a web page to be requested from another domain outside the domain from which the first resource was served.
CORS is enabled by default, with standard settings.

All configuration options are described in the [CORS filter section.](https://quarkus.io/guides/http-reference#cors-filter)

## Logging levels for diagnostics

Verbosity of the Dashjoin Platform is minimized for production workloads.
The default level for logging is ```INFO```.

In order to increase verbosity for the whole platform, you can use
```
QUARKUS_LOG_LEVEL=DEBUG
```

You can also change the log level of a certain category (module or file),
for example to change ```com.dashjoin.launch``` logging to ```DEBUG```:
```
QUARKUS_LOG_CATEGORY__COM_DASHJOIN_LAUNCH__LEVEL=DEBUG
```

## Version History

### 1.0 (May 2021)

* Launch of the platform

### 2.0 (Jan 2022)

* Extended support for databases: MongoDB, ArangoDB, RDF
* Support for graph queries: database drivers can implement graph / path queries, widgets can display graph query results and the platform has basic support for OpenCypher
* Chart improvements: support for stacked bar charts, ability to configure charts with all ChartJS options
* New Function: the "receive" function supports streaming data / IoT use cases
* App development / lifecycle: apps can be written collaboratively on GitHub, auto-installed upon platform launch
* Functions and databases can be deployed as micro-services using the RemoteDatabase driver

### 2.1 (Apr 2022)

* UI: HTML component, icons editor and display icon specification, run write queries from catalog, JSONata editor, MAP widget, PDF export
* ETL: streaming XML, YAML, transparent HTTP caching
* JSONata: 100% compatibility to JSONataJS, functions with multiple parameters
* Graph Search: PathQL integration
* Data Model: JSONb arrays can be foreign keys, allow specifying external ontology

### 2.5 (July 2022)

* UI
  * Components can be scheduled to redraw live data
  * Chart, table and tree widget support JSONata in addition to DB queries
  * Page variables can be set via the URL
  * Charts are clickable and navigate to the respective instance page
  * Forms support document upload
* Search: Results can be restricted per database and table
* Data Model
  * Databases, tables and properties can be assigned a "title" that is used in forms and hyperlinks
  * A description can be set for databases, tables and properties, enhancing the technical metadata with semantics
  * Support for SQL views
* SDK
  * Monaco editor integrated for editing SQL, HTML, and CSS
  * Introduced CSV parsing options
  * New openText function allows web scraping

### 3.0 (Oct 2022)

* UI
  * Query editor preview enhanced for complex queries
  * Query catalog improvements for scripts and write queries
  * Display and table widgets support showing images, hyperlinks and lists
* Query processing
  * Support for multiple SQL result sets
  * Streaming DB copy
  * Better support for stored procedures
* Access control
  * Row level security
* SDK
  * Ability to provide alternative development DBs and REST services
  * Platform helps in identifying missing / orphaned queries / functions
  * Platform offers JSON:API and ODATA interfaces
  
### 3.1 (Dec 2022)

* UI
  * Create and edit queries directly from layout editor
  * Ability to block entire pages for certain user roles
  * Easy customization of the toolbar for different user roles
* Query processing
  * Support union queries in query preview
* SDK
  * Support downloading binary data

### 3.2 (Jan 2023)

* OpenAPI
  * Dashjoin Apps can expose OpenAPI interface
  * Implement existing OpenAPI specification via functions
  * SwaggerHub integration
* Platform
  * ARM support
  * CORS configuration
* UI
  * Optional confirmation dialog for button widget
* SDK
  * Ability to include static assets in apps

### 4.0 (May 2023)

* AI & ML
  * Docker container / REST API for deploying custom models
  * Image, face, and optical character recognition container
  * Large language model for translation services
  * Large language model for chat and instructions
  * JSONata bindings for OpenAPI and Dashjoin AI & ML APIs
  * Automatic entity reconciliation and classification
* JSONata notebooks
  * Ad hoc queries supported via JSONata
  * File upload to JSONata notebooks
  * Ad hoc ETL via JSONata
* Data Model
  * Entity relationship schema visualization
  * Table statistics
* Platform
  * System exec JSONata function
  * Improved SQLite insert performance
* SDK
  * GIT operations available via JSONata

### 5.0 (Jan 2024)

* UI
  * Revamped user interface with several theme customization options
  * WYSIWYG drag and drop layout editor
  * Form layout integrated into the layout editor
  * Edit and arrange diagrams and flow charts using the diagram widget
  * Notebooks support map, table, and chart visualizations
* Platform
  * Improved JSONata performance
* SDK
  * Write your own widgets using any 3rd party JavaScript library and integrate them into the layout editor
  * Manage your app versions and unit testing via the new Dashjoin Studio
  * Dashjoin Studio bundles all required tools and makes them available right in your browser

### 5.1 (April 2024)

* Dashjoin AI Assistant
  * Provisions a powerful large language model in a GDPR compliant way
  * Allows defining document collections that the AI can use to answer questions
  * Fully secured and ready to be managed by role based access control
* UI
  * AI Chat Widget to interface with the AI Assistant
  * Graph widget to explore the data graph - can be configured via JSONata and OpenCypher graph queries
* Platform
  * New cloud offering includes PostgreSQL and flexible workloads
  * Multi-tenant playground online
* SDK
  * Optimized performance for JSONata openExcel
  * JSONata curl command as a flexible HTTP client
  * openHtml function to scrape webpages

### 5.2 (July 2024)

* UI
  * Ability to specify redirect behavior after edit / delete
  * Delete confirmation for table bulk delete
  * Button form can be pre-populated
  * Rows per table can be set
  * Conditional rendering for all widgets
  * onRender JSONata hook for all pages
  * Multi file upload in forms
  * Filter improvements
* Platform
  * Ability to track platform users' first and last login times
  * Incremental ETL from file resources
* SDK
  * JSONata upsert function
  * Support credential store for any kind of REST header / API key

### 5.3 (Oct 2024)

* UI
  * Analytics widget allows users to easily apply filters to charts and tables
  * Voice (speech to text) input form element
  * Support for comparators in table filters
  * Enhanced JSONata support for the tree widget
  * Container widget allows rendering a child for each array item
  * Forms support entering arrays of foreign keys
* Platform
  * Docker container / REST API for extracting text from PDF, Word, and HTML files
  * Support PostgreSQL array type
  * Support anonymous guest login
* SDK
  * Support for externalizing JSONata into separate files
  * JSONata text to speech function
  * curl supports socket timeout

### 5.4 (Jan 2025)

* UI
  * Stepper and Tab widgets
  * Support wide tables by aligning table controls to the right side of the screen
* Platform
  * I18N Support
  * Smart externalization of multi line JSONata
  * Allow forms to be configured dynamically via data and expressions
  * JavaScript as an alternative to JSONata
* SDK
  * GenerateExcel function
  * Functions to display progress and modal dialogs

### 6.0 (Apr 2025)

* Dashjoin AI Assistant
  * Write Python / AI code in an embedded Jupyter environment
  * Add custom AI code to your Dashjoin app and deploy it in production
  * Leverage Dashjoin functions as AI tools for agentic reasoning
  * API support for RAG document collections
* Security
  * Login with 2FA and Passkey
* UI
  * Datagrid widget to allow excel-style editing of multiple records
  * WYSIWYG editor with custom menus to run AI & actions
  * QR code and camera access from forms
  * Mobile UI Enhancements
  * Mobile / responsive table layout
  * Tree widget can display a nested icon list (e.g. for use in the side bar)
  * Analytics widget supports IN operator
* SDK
  * Upload files widget plus platform WebDAV support
  * Faster build process for custom widgets
  * New functions to generate CSV, YAML, and XML
  * Row based access control supports queries and list of owners for a record

### 6.1 (July 2025)

* UI
  * Dashjoin Apps are installable as Apps on all Operating Systems (Windows, MacOS, iOS, Android)
  * Revamped AIChat widget
* Platform
  * Improved loading time over small bandwidth
* SDK
  * chat function for simplified LLM calls / leveraging Dashjoin functions as tools
  * Parameter metadata for Invoke function allow for better interoperability with LLMs and use in OpenAPIs
  * Easy extensibility of Apps on HTML/JS level (e.g. for adding Google Analytics)
  * Ability to customizing multiple instances of an App

### 6.2 (Oct 2025)

* UI
  * Extended support for form styling and validation
  * Support for ordering arrays in forms
  * Support for scanning several bar code and data matrix formats
  * Graph widget can show / hide node and link labels
* SDK
  * Dashjoin vibe coding / AI friendly documentation
* Dashjoin AI Assistant
  * MCP tool support
  * Allow exposing platform functions to AI
  * Whisper support
  * Support for uploading several new file formats
  * Improved RAG performance
  * Allow configuring multiple models and model options

### 7.0 (Mar 2026)

* Dashjoin AI Assistant
  * Vector / RAG database is exposed as a Dashjoin database
  * AIApps allow defining combinations of prompts, tools, documents, and models for various use cases
  * Support for local LLMs, Anthropic, OpenAI, Mistral, etc.
  * Multimodal chat
  * Ability to automatically sync documents into the RAG database
* UI
  * Streaming support in chat widget
  * Chat widget allows Context augmented generation
  * Modal dialog supports all form features
  * Chat visualizes sources and tools
  * Graph widget usability improvements
  * Conditional form elements
  * Ability to process complex data structures embedded in a QR code
* Platform
  * Docker compose deployment including out of the box Vector DB and MCP server
  * Ability to schedule ETLs & functions

### 7.1 (Sep 2026)

* Dashjoin AI Assistant
  * Support Open Knowledge Format
  * Broaden RAG file support
  * Support LLM JSON / thinking mode
* UI
  * AI assisted data catalog
* Platform
  * Copilot active in Dashjoin Studio
  * New setIfAbsent function
  * Support reusing query parameter
  * Enhanced CORS support

### 7.2 (Nov 2026)

* Vibe Coding Support
  * A set of agent skills that teaches Dashjoin to AI
  * Ability to compile, lint, and test Apps
  * Better support for debugging expressions
* UI
  Ability to control max logins per user
* Platform
  * New concept of a function library to manage and unit test reusable JSONata logic
  * More fine-grained access control for WebDAV
  * Ability to run functions in elevated mode
  * Better support for App GIT branches
  * Introduced try / catch for JSONata

### 8.0 (Jan 2027)

* New User Interface (see [Migrating to 8.0](migration.md))
  * Modern, faster UI that renders existing layouts unchanged
  * Path based URLs (/page/Info instead of /#/page/Info)
  * Layouts on a 12 column grid with Tailwind classes; app theme and dark mode via assets/theme.css
  * New in-place layout editor with widget forms generated from the platform's widget definitions
  * Configurable app frame (toolbar, sidebar, header) per page
  * Login page and cookie banner defined as layouts
  * Custom React widgets stored in the app and compiled in the browser (no build required)
  * Editable tables, richer maps, and graph "find connection"
  * App testing with @dashjoin/test
* Platform
  * Browser sessions with HttpOnly cookies and CSRF protection
  * Widget definitions (widgets.json) as the basis for the layout editor, lint, and JSON schemas for Dashjoin Studio
  * Long running functions run as background jobs that can be cancelled: $startJob, $cancelJob, $jobs, $jobProgress (see [Running Functions as Jobs](developer-reference.md#running-functions-as-jobs))
  * ETL performance: batched native upserts on Postgres and SQLite, batched deletes and faster refresh runs
  * Host bound credentials: credentials list the URLs they belong to and are sent automatically with requests to these URLs
* SDK
  * Extended Email support: OAuth2 login for Gmail and Office 365, reading the inbox via IMAP, richer send options
  * Better Excel support: $openExcel reads sheets, ranges, named tables and single cells; $generateExcel fills templates
* Developer Tools
  * VS Code plugin for Dashjoin Studio and local VS Code
  * Advanced auto-complete: JSONata highlighting, completion and hover docs for JSONata and Dashjoin functions, also inside app files
  * Lint: $djLint findings shown in the Problems panel at the affected property
  * JSON validation: JSON schemas for pages, widgets, databases, functions and settings
