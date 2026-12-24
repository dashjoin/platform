# Functions

Apart from changing data in databases, Dashjoin can call functions on the backend. Functions come in two flavors: First, there are functions that simply extend
the functionality you can use in expressions. An example would be a simple toUpperCase function that transforms a string to upper case.
These functions are described in the [JSONata Expression Reference](jsonata-reference.md). Second, there are configurable functions. These work very much like their counterpart,
however, they require additional configuration parameters. An example would be a function to send an email. The actual function call requires you to specify subject, sender, receiver, and the body. But you would not want to have to repeat the email server address and credentials every time. So you can
register an instance of email service with specific parameters and call it email-service-1. This page describes the latter configurable functions.

[Click here](https://www.youtube.com/watch?v=XuymQh6aMIk) for a demo video.

## Function Reference

The system supports the following functions. Each section lists the function configuration parameters that are constant any time this function is called as well as the parameters that are specific for each invocation.

### AIApp

Allows configuring an AI application that can be called from the AIChat widget or any other JSONata expression:

Configuration

* systemPrompt: the AI system prompt to instruct AI behaviour
* ai: URL of the KnowledgeBase database. Only required if there are multiple KnowledgeBases.
* model: name of the AI model to use - those can be configured in settings.yml (see AI & ML integration for details)
* tools: names of the tools the AI is allowed to use. Tools can be Invoke functions with comment and parameter annotations, builtin MCP tools configured in the MCP proxy, or tools of an external MCPServer
* tags: all documents with these tags are used as the RAG source
* documents: individual documents to be used as the RAG source. Documents are loaded into the KnowledgeBase with a standard ETL (see [Loading Documents via ETL](ai-ml-integration.md#loading-documents-via-etl))

Invocation parameter

* array: array of messages containing role and content. Note that if the last content contains #full, the entire RAG corpus will be added to the request. This is called Cache-Augmented Generation (CAG) and is suitable for smaller document sets that fit in the LLM context.
If the content contains #query, the text behind the query marker is used as a RAG query. Consider the following example: can you explain the difference between RAG and CAG #query RAG CAG. In this case the documents would be search using the term "RAG CAG" rather than the entire question. This can be used to optimize RAG retrieval accuracy.

If you would like to invoke the LLM using JSON mode, you can pass the target JSON Schema as follows:


```
$parseJson(
  $call('aia', {
    'response_format': { 
      'properties': {
        'res': {
          'type': 'array'
        }
      }
    },
    'messages': [
      {
        'role':'user', 
        'content': 'list of European capitals with a population of at least 3 million'
      }
    ]
  }).choices.message.content
)
```

This returns the following JSON structure:

```
{
  "res": [
    "Berlin",
    "Madrid",
    "Rome",
  ...
```

Note that the top level schema must contain "properties" and the returned value is always an object. 
The AIApp function makes sure the schema is compatible with the LLM requirements. 
For instance, if "type" is omitted, it is assumed to be "string".

### RestJson

Calls an external REST service. If you need more control over the how the call is performed, please use the JSONata function curl.

Configuration

* url: the URL of the REST service to call (the URL may contain template variables `${var}` which are replaced with the respective argument field)
* username: optional HTTP basic authentication user name
* password: optional HTTP basic authentication password
* method: GET or POST
* headers: HTTP headers
* contentType: content-type header application/json or url-form-encoded
* apiKey: if true, use username / password as another header - this feature can be used to pass API keys etc. while not having to show the key in plain text in the header input form. If this value is omitted or false, username and password are converted to a basic authentication header
* timeoutSeconds: Optional HTTP timeout in seconds (default is 10s)
* insertCredentials: array of field names. If set, any key:value found in the object passed is replaced with key:value of the credential with name "value" (Dashjoin Studio only)

Invocation parameter

* object: If object is specified, POSTs the object serialized as JSON. If object is null, GETs the result

Return value

* JSON result returned by the service

### Email

Sends an email via SMTP.

Configuration

* server: gmail and office365 fill in the SMTP / IMAP host, port and TLS settings. Choose custom (or leave empty) and use properties for other servers
* username: username to log into the email service (usually the mailbox address). Also used as sender if the invocation does not specify from
* password: password to log into the email service. Not required if oauth is set
* oauth: optional ID of an [OAuth2Credentials](#oauth2credentials) function. If set, the function logs in via XOAUTH2 using an access token. This is required for Office 365 and recommended for Google Workspace, since both are phasing out password logins
* properties: [Jakarta Mail properties](https://jakarta.ee/specifications/mail/2.1/apidocs/jakarta.mail/jakarta/mail/package-summary) such as mail.smtp.host and mail.smtp.port. These override the server preset. Connections time out after 30s (connect) and 60s (read) by default; use mail.[protocol].connectiontimeout and mail.[protocol].timeout (in ms) to change this

If neither server nor properties are set, the function does not send anything and returns a description of the email (useful for testing).

Invocation parameter

* from: email sender in RFC822 syntax (defaults to username)
* to: comma separated list of recipients in RFC822 syntax
* cc: comma separated list of CC recipients
* bcc: comma separated list of BCC recipients
* replyTo: comma separated list of reply-to addresses
* subject: email subject line
* text: plain text body
* html: HTML body. If both text and html are specified, they are sent as alternatives
* inReplyTo: messageId of the email being answered (see [EmailInbox](#emailinbox)). Sets the In-Reply-To and References headers so that mail clients show the reply in the same thread
* references: space separated message IDs of the thread (defaults to inReplyTo)
* headers: object with additional headers
* attachments: array of objects with filename, optional contentType and one of path (a file in the upload folder, e.g. upload/report.pdf), content (base64) or text

Return value

* object with status "Sent" and the messageId of the email

Example:

```
$call('email', {
  'to': 'customer@example.com',
  'subject': 'Re: ' & subject,
  'html': '<p>Thank you, we received your order.</p>',
  'inReplyTo': messageId,
  'attachments': [{'path': 'upload/confirmation.pdf'}]
})
```

### EmailInbox

Reads and manages a mailbox via IMAP. The configuration is the same as for [Email](#email) (server, username, password, oauth, properties).

Invocation parameter

* action: list (default), get, attachment, folders, markRead, markUnread, flag, unflag, move
* folder: the folder to work on (default INBOX)
* list filters: unread (true / false), since (ISO date or date time), from (sender contains), subject (subject contains)
* sinceUid: list only messages with a UID greater than this one (oldest first). Use this to process new messages incrementally
* limit: maximum number of messages to list (default 50). Without sinceUid, the newest messages are returned
* body: include the text and html bodies in the list (default true)
* markRead: mark the listed messages as read
* uid / uids: the message(s) for get, attachment and the actions
* target: target folder of move (e.g. "Processed", "Archive" or "Deleted Items")
* index: attachment index (default 0)
* saveAs: attachment: save the attachment to this path in the upload folder (e.g. upload/inbox/invoice.pdf) instead of returning its content

Return value

* list, get: messages with uid, uidValidity, folder, messageId, inReplyTo, references, from, fromName, to, cc, replyTo, subject, date, received, seen, flagged, answered, text, html and attachments (index, filename, contentType, size). Reading messages does not mark them as read
* attachment: filename, contentType, size and either content (base64) or path
* folders: list of folder names
* markRead, markUnread, flag, unflag: number of updated messages, move: number of moved messages

UIDs are stable within a folder unless the folder's uidValidity changes. Only the selected messages are downloaded, so listing a few messages is fast even on large mailboxes. Searches (unread, since, from, subject) run on the mail server.

#### Processing incoming email

Email driven processes can be implemented with a [scheduled](#scheduling) Invoke function that reads new messages,
stores them in a table and moves them to a "Processed" folder. If processing fails, the message stays in the inbox and is retried on the next run.
Attachments can be saved to the upload folder and processed with [Doc2data / Excel2data](appendix-jsonata.md) or an [AIApp](#aiapp):

```
{
  "ID": "process-inbox",
  "djClassName": "org.dashjoin.function.Invoke",
  "every": "5m",
  "roles": ["scheduler"],
  "expression": "$call('inbox', {'limit': 20}).(
    $create('sqlite', 'TICKETS', {'MESSAGE_ID': messageId, 'SENDER': from, 'SUBJECT': subject, 'BODY': text});
    $call('inbox', {'action': 'move', 'uid': uid, 'target': 'Processed'})
  )"
}
```

Alternatively, keep the highest UID processed in a table and pass it as sinceUid.

Note that email content is untrusted input. Be careful when passing it to AI tools that can modify data, and do not display email HTML without sanitizing it.

### Invoke

Allows saving an expression on the server. When run, we evaluate / apply the expression with the data context passed as an argument.

Configuration

* expression: The expression to save and run when invoked
* parameters: optional description of the object expected by the function, used by AI tools and the OpenAPI spec. This is a map of parameter names to
  type, description, and required (not a JSON Schema), e.g. `{"x": {"type": "number", "description": "first number", "required": true}}`
* runas: optional role the expression runs as (see [Running Invoke Functions as a Role](concepts.md#running-invoke-functions-as-a-role))

Invocation parameter

* object: the expression evaluation context (see [JSONata in Invoke Functions](concepts.md#jsonata-in-invoke-functions))

Return value

* expression result

### Credentials

Allows saving credentials that can be referenced by the JSONata curl function. This is done by
specifying the authorization header and setting it to the name of the credential:

```
$curl("GET", "http://localhost:8080/rest/manage/version", {}, {"Authorization": "credential name"})
```

This works for both basic authentication and passing an API key via some generic HTTP header.

Configuration:

* username: credential username
* password: credential password
* apiKey: if true, use username / password as another header - this feature can be used to pass API keys etc. while not having to show the key in plain text in the header input form. If this value is omitted or false, username and password are converted to a basic authentication header
* urls: optional URL prefixes the credential is sent to automatically (see below)

Examples:

Basic authentication: create a Credentials function with ID "dashjoin", username "admin" and password "djdjdj".
The call below sends the header "Authorization: Basic YWRtaW46ZGpkamRq":

```
$curl("GET", "http://localhost:8080/rest/manage/version", null, {"Authorization": "dashjoin"})
```

Bearer token / API key: create a Credentials function with ID "openai", username "Authorization",
password "Bearer sk-..." and apiKey set to true. The header named by username is set to the password:

```
$curl("GET", "https://api.openai.com/v1/models", null, {"Authorization": "openai"})
```

If the service expects the key in a different header (e.g. "X-API-Key: ..."), set username to "X-API-Key".
The Authorization header is still used to reference the credential, but it is removed before the request is sent,
so the call above sends only "X-API-Key: ...".

Secrets in the request body: some services expect the secret in the payload (e.g. a login form).
Use the header "dj-insert-credentials" to list the fields of the data object (a single field name or an array)
whose value is the ID of a Credentials function. The value is replaced with the password (apiKey = true) or the basic authentication value (apiKey omitted or false):

```
$curl("POST", "https://example.com/api/login", {"user": "admin", "password": "exampleLogin"}, {"dj-insert-credentials": ["password"]})
```

Users must have one of the roles of the Credentials function in order to use it (admin only if it has no roles).

Sending credentials automatically: list URL prefixes in urls, and the $open... and $stream... functions
($openCsv, $openExcel, $openJson, $openText, $openWord, $openXml, $openYaml, $streamCsv, $streamJson, $streamXml, $streamData)
send the credential with every request to a matching URL - no argument is needed:

```
$openJson("https://api.example.com/v1/orders")
```

A prefix matches http(s) URLs with the same scheme, host and port whose path starts with the prefix's path, e.g.
https://api.example.com/v1 matches https://api.example.com/v1/orders but not https://api.example.com/v2 or
https://api.example.com.evil.org. A host starting with *. matches all its subdomains (https://*.sharepoint.com).
If several credentials match, the one with the most specific prefix is used (an exact host before a wildcard, then the longer path).
The credential is not sent if the URL contains a user name itself (https://user:password@...).

$curl and $ls use the urls as well. For $curl, an explicit Authorization header (a credential name or a literal value) takes precedence,
and headers set explicitly are never replaced. Unlike the $open... functions, $curl does not translate SharePoint links to Microsoft Graph,
so it can still call SharePoint's own REST API.
This works for basic authentication, API keys and [OAuth2Credentials](#oauth2credentials). As with $curl, users must have one of the credential's roles;
otherwise the request is refused.

### OAuth2Credentials

OAuth2 credentials for server to server access (no user interaction). The function obtains access tokens from the provider's token endpoint
and caches them until shortly before they expire. They are used by the [Email](#email) and [EmailInbox](#emailinbox) functions (oauth setting)
and can be referenced like [Credentials](#credentials) in $curl and RestJson (insertCredentials), where they produce the header "Authorization: Bearer ...".

Configuration:

* provider: microsoft, google or custom
* tenant: microsoft: directory (tenant) ID or domain
* username: microsoft / custom: the application (client) ID. google: the service account email (optional if password contains the JSON key file)
* password: microsoft / custom: the client secret. google: the service account JSON key file or its PEM private key
* scope: defaults to https://outlook.office365.com/.default (microsoft, IMAP / SMTP) and https://mail.google.com/ (google). Use https://graph.microsoft.com/.default to call Microsoft Graph via $curl
* subject: google: the user to impersonate if the caller does not name a mailbox. The Email functions impersonate their username
* tokenUrl: optional, overrides the provider's token endpoint (required for custom)

Office 365 setup: register an application in Microsoft Entra ID, create a client secret, add the application permissions
IMAP.AccessAsApp and SMTP.SendAsApp (Office 365 Exchange Online) and grant admin consent. Then register the application's service principal in Exchange Online
and give it access to the mailbox (New-ServicePrincipal and Add-MailboxPermission). This limits the application to the mailboxes it needs.

Google Workspace setup: create a service account, download its JSON key, and allow the service account's client ID the scope https://mail.google.com/
under domain-wide delegation in the Google Workspace admin console. Enable IMAP for the mailbox.

Example: call Microsoft Graph with a credential "graph" whose scope is https://graph.microsoft.com/.default:

```
$curl('GET', 'https://graph.microsoft.com/v1.0/users/invoices@example.com/messages?$top=5', null, {'Authorization': 'graph'})
```

SharePoint and OneDrive for Business: create OAuth2Credentials with provider microsoft, scope https://graph.microsoft.com/.default
and urls https://*.sharepoint.com. The app registration needs the Microsoft Graph application permission Files.Read.All
(or Sites.Read.All) with admin consent. Files can then be read with links as copied from the browser - the address bar,
the path in the details pane, or "Copy link". The platform reads them via Microsoft Graph:

```
$openExcel("https://example.sharepoint.com/sites/Sales/Shared%20Documents/Plan.xlsx")
```

$ls lists SharePoint folders the same way (any link to the folder, optionally with a wildcard). The url of each entry is the folder's path and the entry's name:

```
$ls("https://example.sharepoint.com/sites/Sales/Shared%20Documents/*.xlsx").$openExcel(url)
```

### MCPServer

Allows configuring an external MCP server. Tools offered by this server can be attached to AIApp.

Configuration

* url: MCP server URL
* username: credential username
* password: credential password
* apiKey: if true, use username / password as another header - this feature can be used to pass API keys etc. while not having to show the key in plain text in the header input form. If this value is omitted or false, username and password are converted to a basic authentication header

## Mapping Functions

Mapping functions are specialized functions that have no invocation parameters and outputs.
They are used to write data into a database and can be run in a scheduled fashion.
All mapping functions perform the following three steps.

[Click here](https://www.youtube.com/watch?v=ZsjyucALidY) for a demo video.

### Gathering Data

It is up to the mapping function how this task is achieved. The only requirement is that the function
gathers a set of tables. 

### The Mapping Step

This step is common to all mapping functions and is supported by a specialized mapping editor. The mapping step
transforms the gathered set of tables into another set of tables. The mapping step supports the following operations:

* remove table: a table from the initial step can be removed / ignored
* remove column: drops a column from a table
* rename table: a table from the initial step can be renamed
* rename column: renames a column in a table
* add table: a table can be added by providing the name of an initial table
* add column: a column can be added to a table
* modify column: sets the column to a new expression (the default simply copies the original value 1:1 using `$.columnname`; please see the [JSONata Expression Reference](jsonata-reference.md) for more details on expressions)
* extract table: if an input table contains a column with array values, extracts the union of these arrays into a new table

### The Save Step

The save step writes the output of the mapping step into the database. The following modes are supported:

**Ignore**

Simply add the data (update in case the record already is in the DB, insert if not). We follow the "normal" update semantics meaning that key=null actually deletes the value in the DB, whereas missing keys remain untouched.

Database

| id | _dj_source | name |
|----|------------|------|
| 1  |            | Joe  |
| 2  |            | Mike |

Extracted Data from ETL "ignore"

| id | name |
|----|------|
| 1  | John |
| 3  | Nate |

Result

| id | _dj_source | name |
|----|------------|------|
| 1  |            | John |
| 2  |            | Mike |
| 3  | ignore     | Nate |

Row 1 is updated. Row 2 remains unchanged. Row 3 is added and thus gets marked as having source "ignore".

Extracted Data from ETL "ignore"

| id | name |
|----|------|
| 1  | John |
| 4  | Jane |

Result

| id | _dj_source | name |
|----|------------|------|
| 1  |            | John |
| 2  |            | Mike |
| 3  | ignore     | Nate |
| 4  | ignore     | Jane |

Row 4 gets added. Row 3 remains even though it is no longer in the extraction result.

**Refresh**

All records from the target tables that have the _dj_source column matching the ID of this function are updated. If a key is no longer present in the new data, the record is deleted.

Database

| id | _dj_source | name |
|----|------------|------|
| 1  |            | Joe  |
| 2  |            | Mike |

Extracted Data from ETL "refresh"

| id | name |
|----|------|
| 1  | John |
| 3  | Nate |

Result

| id | _dj_source | name |
|----|------------|------|
| 1  |            | John |
| 2  |            | Mike |
| 3  | refresh    | Nate |

The first run of "refresh" has the same effect as "ignore".

Extracted Data from ETL "refresh"

| id | name |
|----|------|
| 1  | John |
| 4  | Jane |

Result

| id | _dj_source | name |
|----|------------|------|
| 1  |            | John |
| 2  |            | Mike |
| 4  | refresh    | Jane |

The third row, which was added by "refresh" previously, is deleted and row 4 is added.

**Delete All**

All records from the target tables are deleted, if createSchema is true, the tables are also dropped in case columns are no longer needed or previously had another datatype.

Database

| id | _dj_source | name | age |
|----|------------|------|-----|
| 1  |            | Joe  | 33  |
| 2  |            | Mike | 44  |

Extracted Data from ETL "delete-all"

| id | name |
|----|------|
| 1  | John |
| 3  | Nate |

Result

| id | _dj_source | name |
|----|------------|------|
| 1  | delete-all | John |
| 3  | delete-all | Nate |

The table content is deleted. If create schema is specified, the age column is also deleted.
Rows 1 and 3 get added with the respective source.

Extracted Data from ETL "delete-all"

| id | name |
|----|------|
| 1  | John |
| 4  | Jane |

Result

| id | _dj_source | name |
|----|------------|------|
| 1  | delete-all | John |
| 4  | delete-all | Jane |

The table content is deleted and rows 1 and 4 are added.

**Sync**

The sync mode works like Ignore. In conjunction with the foreach expression, it can be used to keep
the database in sync with a file system or a web download location, by deleting certain entries.
This is explained in the next section.

## Mapping Function Reference

### ETL

The ETL function uses an expression as input into the mapping process.
The expression result can be a map of table names to an array of rows (JSON objects).
If the expression result has a simpler structure (for instance only a single table),
the ETL function wraps this in a default table called "table".

If you want to load a large amount of data, you can use the "foreach" expression to specify
how to split the loading process into smaller parts. Assume you have a directory with
thousands of files to load. The foreach expression can list the files using `$ls("url")`.
The expression then specifies how each file is handled. Its `$` context is set to
each individual URL and the expression and subsequent ETL are called for each URL individually.

Note that you can also stream large JSON, XML, or CSV files via the streamJson, streamXml, and streamCsv
functions. In this case, these functions split a large file into smaller chunks which are then
passed to the mapping expression.

The setting "ETL worker threads" can be used to achieve parallel writes to the database.
This setting is only applicable if a foreach expression is specified.
In this case, the setting "ignore ETL errors and continue process" specifies that any error
that occurs when streaming a large file (e.g. a formatting error towards the end of the file)
or when workers map and write the contents to the database (e.g. due a malformatted date string)
are ignored and do not stop the other workers.

### ETL Sync

The foreach construct also allows you to conveniently keep the database in sync with a set of files
on the file system or the web. Consider the following foreach expression:

```
$ls("file:upload")
```

It returns a list of objects describing files in the upload folder. Let's assume those are JSON
files, that are mapped to the database using this expression:

```
{
  "url": url,
  "modified": modified,
  "content": $openJson(url)
}
```

Now we can compute the urls and modified timestamps that are in the database:

```
$all(db, table).{'url': url, 'modified': modified} // please use a native distinct query for large datasets
```

The platform offers the etlSync function that computes the set of URLs that must be loaded
for the next run and the records that might have been deleted using the URLs and modified
pairs:

```
$etlSync($ls("file:upload"), $all(db, table).{'url': url, 'modified': modified}, "url")
```

This example compares the files in the upload folder to the records in the database table, matching them using the 'url' field.
If the modified / etag / version field of the filesystem is greater than the respective field in the database, the file
will be included in the result. Consider the example below that shows a sync ETL function:

```
{
    "ID": "sync",
    "djClassName": "com.dashjoin.function.ETL",
    "expressions": {
        "foreach": "$etlSync($ls('file:upload'), $all('db', 'table'), 'url')",
        "expression": "{'url': url, 'modified': modified, 'content': $openText(url)}"
    },
    "oldData": "Sync",
}
```

We use the etlSync function in the foreach expression to compute the list of files that needs to be loaded.
The expression maps the file to the database record as usual.
The etlSync function can also determine which files are in the database but no longer on the filesystem.
The mode "Sync" indicates, that deleted and modified files will be removed from the DB first.

### Receive

The receive function allows handling cases, where the platform is being sent data that is to be processed and saved into a database.
This use case is common in IoT scenarios where a stream of sensor data is passed via the REST API.
The Receive function can be configured like the ETL function and allows mapping the data into the desired structure.
The create schema parameter works like in the ETL case and optionally adapts the underlying schema to accommodate new fields and tables.
Receive defines a parameter called sample where a stream data sample can be added.
This sample data is used to edit the mapping.
Note that Receive always appends the new data like the Ignore mode in the ETL case. The difference is that there
is no expression that fetches data. Instead, the data is passed via the API call.

## Running Functions as Jobs

A function that runs for minutes or hours, like a large ETL or an Invoke function that runs thousands of queries,
should not run inside a browser request: proxies end such a request after a timeout (often with HTTP 524),
and the user cannot stop it. Run it as a job instead. A job runs in the background and the call returns right away.

The "Run" button on the function page and the "Run" action of the function table start the function as a job.
In an expression, `$startJob(function, argument?)` does the same:

```
$startJob('import')
```

The rules for jobs:

* Only one job per function runs at a time. Starting a function again while its job is queued or running fails
  with "Function import is already running"
* The job runs with the identity and roles of the user who started it, so the function's roles and row-level security
  apply as they would for `$call`
* The function records its progress: start, end and status ("running...", "success", "cancelled by user" or the error).
  The function page and `$jobs()` show it
* `$call` still runs a function directly within the request, as before. Calling an ETL with `$call` while that ETL
  runs as a job fails, so that two loads do not write the same tables at the same time
* A function called from a job, for instance an ETL called by an Invoke function, runs in the same job:
  cancelling the job cancels both

### Cancelling a Job

The "Cancel" button on the function page and the "Cancel" action of the function table cancel a running job.
In an expression, use `$cancelJob('import')`. It returns false if the function is not running.
Only the user who started the job and admins can cancel it.

Cancelling does not abort the job immediately. The job ends at its next check point:

* every call of a platform function like `$query`, `$read` or `$saveTable`
* `$jobProgress`
* every row an ETL writes, every item of a foreach ETL, and between the gather, mapping and save steps

Everything written before the cancel stays in the database. A cancelled ETL with the "Refresh" mode skips its delete step,
so a partial load does not delete records that the full load would have kept. The "Delete All" mode empties the tables
before it loads, so after a cancel the tables hold only the records loaded so far.
A job that spends a long time in a single call, for instance one slow HTTP request or SQL query, notices
the cancel only after that call returns.

### Reporting Progress from JSONata

An ETL reports its progress by itself. In a long loop of an Invoke function, call `$jobProgress(status)`:
it records the status and is a check point at which the job can be cancelled. Outside a job, it does nothing.

```
$map($ids, function($id, $i) {(
  $jobProgress('order ' & $i & ' of ' & $count($ids));
  $read('northwind', 'ORDERS', $id)
)})
```

To keep the writes to the function catalog low, a status is recorded at most every 10 seconds per function
(see DASHJOIN_FUNCTION_STATUS_INTERVAL in [Environment](installation.md#environment)). Start, end and the final status
are always recorded.

Note the difference to `$progress`: `$progress` shows a message to the user waiting for a browser request,
`$jobProgress` records the status of a background job.

### Starting and Monitoring Jobs from a Page

A page starts a job with a button and shows its state in a container with a `redrawInterval`, which reads the data again
every few seconds:

```
{
  "widget": "container",
  "redrawInterval": 5,
  "children": [
    {
      "widget": "button",
      "text": "Import",
      "onClick": "$startJob('import')"
    },
    {
      "widget": "display",
      "display": "$read('config', 'dj-function', 'import').{'start': start, 'end': end, 'status': status}"
    }
  ]
}
```

`$jobs()` lists the queued and running jobs with name, function, user, started, state (queued or running),
cancelling and status. Non-admins see only their own jobs.

## Scheduling

Functions can be scheduled to run periodically. Using Dashjoin Studio, you can either set an interval or a cron schedule.
Use cron if your jobs should run based on a calendar, every weeknight at 2am, for instance. Use intervals for
simple schedules like: run every hour.

When a function is run by the scheduler, it uses the role "scheduler". Therefore, make sure that the function roles include this role.
A scheduled run is a [job](#running-functions-as-jobs): it records its progress and can be cancelled. If the previous run
of the function is still active when the next one is due, the next run is skipped.
Consider the following example that runs an invoke function every hour (note that the function is run without input parameter):

```
{
    "ID": "interval",
    "djClassName": "org.dashjoin.function.Invoke",
    "expression": "...",
    "every": "1h",
    "roles": [
        "scheduler"
    ]
}
```

Please refer to this [documentation](https://quarkus.io/guides/scheduler-reference#intervals) for information about the interval string format.
The next example uses the [cron](https://quarkus.io/guides/scheduler-reference#cron) syntax to run the function every day at 10:15:

```
{
    "ID": "cron",
    "djClassName": "org.dashjoin.function.Invoke",
    "expression": "...",
    "cron": "0 15 10 * * ?",
    "roles": [
        "scheduler"
    ]
}
```

Schedules are read when the platform starts. After adding or changing every or cron, restart the platform or call this API as an admin.
It returns the next execution time of each scheduled function, or the cron syntax error:

```bash
curl -u admin:djdjdj http://localhost:8080/rest/manage/resetSchedule
```

By default, each run of an ETL writes its start, end, and status into the function's record, i.e. into a file in model/dj-function that is under version control.
Set "logStatusOnly": true on ETLs that run often to write this information to the platform log only.
