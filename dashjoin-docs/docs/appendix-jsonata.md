# Appendix: JSONata function library
## Frontend
### acceptLegal
accepts the legal notice (cookie banner) and hides it. Used by the button of a custom legalLayout
```
$acceptLegal()
```
Sample output: 
```json
null
```
### alert
Shows a model popup with a message
```
$alert('FYI')
```
Sample output: 
```json
"OK"
```
### clearCache
clears the HTTP cache - can be used in conjunction with expressions that trigger side effects on the backend
```
$clearCache()
```
Sample output: 
```json
null
```
### confirm
displays a confirmation dialog and returns true if the user clicked yes
```
$confirm('Are you sure') ? 'you clicked yes'
```
Sample output: 
```json
true
```
### dialog
Shows a dialog with a form to enter 'to' and 'content'. If the user submits via 'ok', an object with these fields is returned. alert shows the message as an info / warning / error
```
$dialog({
  'title': 'Send Message',
  'message': 'Please enter your message',
  'alert': 'info',
  'schema': {'type': 'object', 'properties': {'to': {'type': 'string', 'format': 'email'}, 'content': {'type': 'string', 'widget': 'textarea'}}},
  'buttons': [{'label': 'ok', 'submit': true}, 'cancel']
})
```
Sample output: 
```json
{
  "to" : "joe@example.org",
  "content" : "Hi!"
}
```
### download
saves text as a file. The mime type is optional (default text/plain)
```
$download('a,b\n1,2', 'data.csv', 'text/csv')
```
Sample output: 
```json
null
```
### download
saves binary data: with a binary mime type, the content is base64, as $generateExcel() or $openText(url, 'BASE_64') return it. A data URL works as well
```
$download($generateExcel([{'x': 1}]), 'download.xlsx', 'application/vnd.openxmlformats-officedocument.spreadsheetml.sheet')
```
Sample output: 
```json
null
```
### getVariable
Reads a browser session variable
```
$getVariable('homepage')
```
Sample output: 
```json
"/page/Home"
```
### log
Same as console.log()
```
$log('browser')
```
Sample output: 
```json
null
```
### login
signs in as a local user. Used by the sign-in button of the login page layout (logincfg.json)
```
$login(form.username, form.password)
```
Sample output: 
```json
null
```
### loginWith
signs in with the OpenID provider of that name in logincfg.json openIdConfigs, or with a Firebase provider like google
```
$loginWith('Company SSO')
```
Sample output: 
```json
null
```
### navigate
points the browser to the URL
```
$navigate('http://dashjoin.com')
```
Sample output: 
```json
null
```
### navigate
navigates to a page of the app
```
$navigate('/page/Info')
```
Sample output: 
```json
null
```
### navigate
opens the page of a record
```
$navigate({'database': 'northwind', 'table': 'EMPLOYEES', 'pk': [2]})
```
Sample output: 
```json
null
```
### navigate
scrolls the page to the widget with the title 'Top' (widgets with a title have the DOM id dj-<title>)
```
$navigate({'id': 'dj-Top', 'options': {'behavior': 'smooth'}})
```
Sample output: 
```json
null
```
### notify
Shows a message in the snackbar at the bottom of the screen
```
$notify('Hi from the snackbar!')
```
Sample output: 
```json
null
```
### progress
shows a progress indicator with the message 'working...' for 1 second until the expression execution completes
```
(
  $progress({'message':'working...'});
  $sleep(1000)
)
```
Sample output: 
```json
null
```
### progress
shows a progress bar while processing a list. value / max is the progress, detail a second line under the message
```
(
  $rows := [1..5];
  $rows.(
    $progress({'message': 'processing', 'detail': 'row ' & $, 'value': $, 'max': $count($rows)});
    $sleep(500)
  )
)
```
Sample output: 
```json
null
```
### prompt
Prompts the user for an input. Returns the input or undefined if the prompt is cancelled
```
(
  $name := $prompt('What is your name?');
  $name ? ('Hello ' & $name);
)
```
Sample output: 
```json
"Joe"
```
### refresh
refreshes the screen, i.e. all widgets read their data again (call it after changing data)
```
$refresh()
```
Sample output: 
```json
null
```
### register
creates a Firebase account and sends the confirmation link (login page)
```
$register(form.email, form.password)
```
Sample output: 
```json
null
```
### reload
reloads the browser page
```
$reload()
```
Sample output: 
```json
null
```
### resetPassword
sends a Firebase password reset link (login page)
```
$resetPassword(form.email)
```
Sample output: 
```json
null
```
### rest
calls a platform REST path with the user's session (GET unless a method is given). Use a backend function where one exists
```
$rest('/rest/ai/models').data.name
```
Sample output: 
```json
null
```
### setVariable
Sets the browser session variable x to 1. The new value can be read in other places via variable.x
```
$setVariable('x', 1)
```
Sample output: 
```json
null
```
### sleep
sleeps for 1000 milliseconds
```
$sleep(1000)
```
Sample output: 
```json
null
```
### speak
performs a text to english speech for 'Test'
```
$speak('Test', 'en')
```
Sample output: 
```json
null
```
### sse
Calls the AIApp function called aia with messages. Use only in the AIChat widget's onChat expression
```
$sse('aia', [{'role': 'user', 'content': 'hi there'}])
```
Sample output: 
```json
null
```
### stopSpeech
stops any text to speech that's in progress
```
$stopSpeech()
```
Sample output: 
```json
null
```
### translate
Lookup the text in the translation file and return the match for the current locale
```
$translate('dj.save')
```
Sample output: 
```json
"Save"
```
## Backend
### adHocQuery
Run query 'select * from EMPLOYEES' on database 'northwind'
```
$adHocQuery('northwind', 'select * from EMPLOYEES')
```
Sample output: 
```json
[ {
  "EMPLOYEES.EMPLOYEE_ID" : 1,
  "EMPLOYEES.LAST_NAME" : "Davolio",
  "EMPLOYEES.FIRST_NAME" : "Nancy"
} ]
```
### all
get all records of the REQUESTS table in the database 'sqlite'
```
$all('sqlite', 'REQUESTS')
```
Sample output: 
```json
[ {
  "ID" : 1,
  "name" : "Can you please send me an offer",
  "submitted" : "2021-01-01 10:20",
  "customer" : "ALFKI",
  "user" : "user"
} ]
```
### all
get the first ten records of the REQUESTS table in the database 'sqlite', sort by 'ID', descending=true, with the filter customer='ALFKI'
```
$all('sqlite', 'REQUESTS', 1, 10, 'ID', true, {'customer':'ALFKI'})
```
Sample output: 
```json
[ {
  "ID" : 1,
  "name" : "Can you please send me an offer",
  "submitted" : "2021-01-01 10:20",
  "customer" : "ALFKI",
  "user" : "user"
} ]
```
### call
call function 'add' from the function catalog using the provided parameter
```
$call('add', {'x':1, 'y':2})
```
Sample output: 
```json
{
  "result" : 3
}
```
### cancelJob
cancels the running job of the function 'import'. The job ends at its next check point: a call of a platform function like $query, $jobProgress or the next row of an ETL. Rows already written stay. Allowed for the user who started the job and admins. Returns false if the job is not running
```
$cancelJob('import')
```
Sample output: 
```json
true
```
### chat
Call the LLM comlpetion API of OpenAI with the query 'hi', the system prompt 'be funny', and the 'openai' credential
```
$chat('https://api.openai.com/v1/chat/completions', 'hi', [{'role': 'system', 'content': 'be funny!'}], [], {'model':'gpt-4o-mini'}, {'Authorization': 'openai', 'dj-timeout-seconds': 60})
```
Sample output: 
```json
[ {
  "role" : "system",
  "content" : "be funny!"
}, {
  "content" : "hi",
  "role" : "user"
}, {
  "role" : "assistant",
  "content" : "Hello! How can I tickle your funny bone today?",
  "refusal" : null,
  "annotations" : [ ]
} ]
```
### classifyEntities
Reconciles entities and finds common classifications that all entities are an instance of
```
$classifyEntities(['VW', 'Tesla'])
```
Sample output: 
```json
[ "business", "enterprise", "juridical person", "organization", "economic entity", "group" ]
```
### collectMetadata
Reconnects the database and picks up any schema changes
```
$collectMetadata('dj/postgres')
```
Sample output: 
```json
null
```
### create
create a new record in database 'sqlite', table 'REQUESTS'
```
$create('sqlite', 'REQUESTS', {'ID': 7, 'name':'new request'})
```
Sample output: 
```json
{
  "database" : "sqlite",
  "table" : "REQUESTS",
  "pk" : [ 7 ]
}
```
### curl
open the HTTP GET service at the given URL and pass the authorization header
```
$curl('GET', 'http://localhost:8080/rest/manage/version', null, {'Authorization': 'Basic YWRtaW46ZGpkamRq'})
```
Sample output: 
```json
{
  "vendor" : "Dashjoin",
  "name" : "Dashjoin Low Code Development and Integration Platform"
}
```
### curl
open the HTTP GET service at the given URL using the Credentials function 'dashjoin' (username / password, apiKey omitted or false). Instead of a literal header value, the Authorization header is set to the ID of the Credentials function. The platform replaces it with a basic authentication header computed from the stored username and password, so the password never appears in the expression
```
$curl('GET', 'http://localhost:8080/rest/manage/version', null, {'Authorization': 'dashjoin'})
```
Sample output: 
```json
{
  "vendor" : "Dashjoin",
  "name" : "Dashjoin Low Code Development and Integration Platform"
}
```
### curl
call an API that expects an API key using the Credentials function 'openai' with apiKey=true, username='Authorization' and password='Bearer sk-...'. With apiKey=true, the header named by username is set to the password value. Use e.g. username='X-API-Key' for services that expect the key in a different header. The Authorization header is always used to reference the Credentials function by ID. It is removed before the request is sent if username is a different header
```
$curl('GET', 'https://api.openai.com/v1/models', null, {'Authorization': 'openai'})
```
Sample output: 
```json
null
```
### curl
POST a login form where the secret must be part of the request body rather than a header. The header dj-insert-credentials lists the fields of data (single name or array) whose value is the ID of a Credentials function. These values are replaced with the stored password (apiKey=true) or a basic authentication value (apiKey false)
```
$curl('POST', 'https://example.com/api/login', {'user': 'admin', 'password': 'exampleLogin'}, {'dj-insert-credentials': ['password']})
```
Sample output: 
```json
null
```
### delete
delete REQUEST 7 in the database 'sqlite'
```
$delete('sqlite', 'REQUESTS', 7)
```
Sample output: 
```json
null
```
### djLint
Scans the current app for errors and warnings, with the app-wide settings of the dj-config record lint. Each finding ends with the ID of the rule that reported it in brackets, e.g. [unknown-property]
```
$djLint()
```
Sample output: 
```json
"errors and warnings"
```
### djLint
Returns the findings as a list (each with the rule that reported it, its severity and the location in the file); rules can be switched off by ID
```
$djLint({'format': 'json', 'ignore': ['unused']})
```
Sample output: 
```json
[ {
  "file" : "model/page/Info.json",
  "path" : "/layout/children/1",
  "rule" : "unknown-property",
  "severity" : "warning",
  "message" : "unknown property for widget text: titel"
} ]
```
### djLint
Changes the severity of rules (error, warning or hint) for this call; ignore and severity override the dj-config record lint
```
$djLint({'format': 'json', 'severity': {'unknown-property': 'error'}})
```
Sample output: 
```json
[ {
  "file" : "model/page/Info.json",
  "path" : "/layout/children/1",
  "rule" : "unknown-property",
  "severity" : "error",
  "message" : "unknown property for widget text: titel"
} ]
```
### djRoles
Returns the roles of the current user
```
$djRoles()
```
Sample output: 
```json
[ "authenticated", "admin" ]
```
### djUser
Returns the current user
```
$djUser()
```
Sample output: 
```json
"admin@localhost"
```
### djVersion
Returns the platform version information
```
$djVersion()
```
Sample output: 
```json
{
  "version" : "6.1.0-d26fc67-6f4f682",
  "title" : "dashjoin-platform",
  "vendor" : "Dashjoin",
  "name" : "Dashjoin Low Code Development and Integration Platform",
  "buildTime" : "2025-07-31T11:22:48+0000",
  "runtime" : "21.0.6",
  "workingDir" : "/deployments",
  "home" : "/mnt/dashjoin/app",
  "appurl" : "https://github.com/dashjoin/dashjoin-demo"
}
```
### echo
prints 'hi' to the log and returns 'hi'
```
$echo('hi')
```
Sample output: 
```json
"hi"
```
### erDiagram
generate database schema information for database 'sqlite'
```
$erDiagram('sqlite')
```
Sample output: 
```json
"Table REQUESTS{\n  ID INTEGER [primary key]\n  name VARCHAR\n  submitted VARCHAR\n  customer VARCHAR [ref: > CUSTOMERS.CUSTOMER_ID]\n  user VARCHAR\n}"
```
### erDiagram
generate a Mermaid ER diagram for database 'sqlite', e.g. for a Markdown preview in VS Code
```
$erDiagram('sqlite', 'mermaid')
```
Sample output: 
```json
"erDiagram\n  REQUESTS {\n    INTEGER ID PK\n    VARCHAR name\n    VARCHAR submitted\n    VARCHAR customer FK\n    VARCHAR user\n  }\n"
```
### etl
Run an ETL that loads data into the sqlite database with createSchema set to true
```
$etl('', '[{"id":1, "name":"mike"}]', 'sqlite', null, null, true)
```
Sample output: 
```json
null
```
### etlSync
Compares two tables with URL / file information to determine which files changed. These can be used for a delta ETL.
```
$etlSync([{'url':'file:a', 'version': 2}], [{'url':'file:a', 'version': 1}], 'url')
```
Sample output: 
```json
[ {
  "url" : "file:a",
  "version" : 2
} ]
```
### exec
run the script 'bin/test.sh'
```
$exec('bin/test.sh', 'call echo $*')
```
Sample output: 
```json
{
  "out" : "\"call echo $*\"\n",
  "err" : "",
  "code" : 0
}
```
### generateCsv
Returns the parameter as a CSV string
```
$generateCsv([{'x':1}, {'x':2}])
```
Sample output: 
```json
"x\n1\n2"
```
### generateExcel
Returns the parameter as a Base64 encoded Excel file that can be downloaded via the browser
```
$generateExcel([{'x':1}, {'x':2}])
```
Sample output: 
```json
"UEsDBBQACAgIANZ..."
```
### generateXml
Returns the parameter as an XML string
```
$generateXml('test')
```
Sample output: 
```json
"<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"no\"?>\n<root>test</root>"
```
### generateYaml
Returns the parameter as a YAML string
```
$generateYaml({'x': [1,2], 'y': 'test'})
```
Sample output: 
```json
"x: [1, 2]\ny: test"
```
### gitCheckout
Checks out and switches the dashjoin app branch
```
$gitCheckout('mybranch')
```
Sample output: 
```json
null
```
### gitCommit
git commit a set of files
```
$gitCommit('db change', ['dashjoin-demo.db'])
```
Sample output: 
```json
null
```
### gitPull
Pull the dashjoin app
```
$gitPull()
```
Sample output: 
```json
null
```
### gitRestore
git restore 'dashjoin-demo.db'
```
$gitRestore('dashjoin-demo.db')
```
Sample output: 
```json
null
```
### gitStatus
return the git status of the dashjoin app
```
$gitStatus()
```
Sample output: 
```json
[ {
  "path" : "dashjoin-demo.db",
  "type" : "modified",
  "diff" : "diff --git a/dashjoin-demo.db b/dashjoin-demo.db\nindex 6fdb4ce..d29b8f1 100644\n--- a/dashjoin-demo.db\n+++ b/dashjoin-demo.db\nBinary files differ\n"
} ]
```
### hmac
signs a message with the secret of the Credentials function 'cdnSigningKey' (default HmacSHA256, base64). Optional arguments: algorithm (HmacSHA256, HmacSHA384, HmacSHA512) and encoding (base64, base64url, hex). The secret is never returned and can be set with the config value dashjoin.function.[ID].password (e.g. an environment variable). Only users with one of the roles of the Credentials function may use it (admin only if it has none). Wrap $hmac in an Invoke function with runas to let other users sign, e.g. short-lived signed URLs or webhook signature checks
```
$hmac('cdnSigningKey', '/download/book.pdf1700000000')
```
Sample output: 
```json
"Wl0zx3E1Yv0GvQ7rM4lyYH8lGBn6Ivr6rSOtcJ0QTlo="
```
### incoming
get all records from all databases that point to northwind EMPLOYEE 2
```
$incoming('northwind', 'EMPLOYEES', 2)
```
Sample output: 
```json
[ {
  "id" : {
    "database" : "northwind",
    "table" : "EMPLOYEES",
    "pk" : [ 1 ]
  },
  "pk" : "dj/northwind/EMPLOYEES/EMPLOYEE_ID",
  "fk" : "dj/northwind/EMPLOYEES/REPORTS_TO"
} ]
```
### index
In ETL mapping expressions, generates a unique row index ID
```
$index()
```
Sample output: 
```json
42
```
### isRecursiveTrigger
checks if a trigger expression (e.g. onUpdate) calls itself in order to avoid endless recursions
```
$isRecursiveTrigger()
```
Sample output: 
```json
false
```
### jobProgress
reports the progress of a job (shown by $jobs() and on the function page; written to the function at most every 10 seconds). It is also a cancellation point: it throws if the job was cancelled with $cancelJob, so call it in long loops. Does nothing outside a job
```
$map($ids, function($id, $i) { ($jobProgress('item ' & $i); $read('db', 'table', $id)) })
```
Sample output: 
```json
null
```
### jobs
lists the queued and running jobs (non-admins see their own)
```
$jobs()
```
Sample output: 
```json
[ {
  "name" : "import",
  "function" : "import",
  "user" : "admin",
  "started" : "2026-12-11T10:00:00Z",
  "state" : "running",
  "cancelling" : false,
  "status" : "item 42"
} ]
```
### ls
Lists all URLs found at file:upload
```
$ls('file:upload')
```
Sample output: 
```json
[ {
  "url" : "file:upload/openapi.yaml",
  "folder" : false,
  "size" : 480,
  "modified" : 1737640794571,
  "etag" : null
} ]
```
### openCsv
Open 'file:upload/test.csv', parse the semi-colon delimited CSV, convert it to JSON and return it
```
$openCsv('file:upload/test.csv', {'withDelimiter': ';'})
```
Sample output: 
```json
[ {
  "id" : "1",
  "name" : "Joe"
} ]
```
### openExcel
Open 'file:upload/test.xlsx', and return a JSON map of all sheets
```
$openExcel('file:upload/test.xlsx')
```
Sample output: 
```json
{
  "Sheet2" : [ {
    "id" : 1,
    "name" : "Joe"
  } ]
}
```
### openJson
Open 'file:upload/test.json', parse the JSON content and return it
```
$openJson('file:upload/test.json')
```
Sample output: 
```json
{
  "x" : 3.1415
}
```
### openText
Open 'file:upload/test.json' and return it base64 encoded
```
$openText('file:upload/test.json', 'BASE_64')
```
Sample output: 
```json
"ewoJIngiOiAzLjE0MTUKfQ=="
```
### openText
Open 'file:upload/test.json' using ISO_8859_1 encoding
```
$openText('file:upload/test.json', 'ISO_8859_1')
```
Sample output: 
```json
"{\"x\": 3.1415}"
```
### openWord
Open the Word document 'file:upload/test.docx' (.docx) and return its text. Table cells are separated by tabs
```
$openWord('file:upload/test.docx')
```
Sample output: 
```json
"Plan\nname\trole\njoe\teditor\n\n"
```
### openXml
Open 'file:upload/test.xml', parse the XML content, convert it to JSON and return it
```
$openXml('file:upload/test.xml')
```
Sample output: 
```json
{
  "x" : 3.1415
}
```
### openYaml
Open 'file:upload/test.yaml', parse the YAML content, convert it to JSON and return it
```
$openYaml('file:upload/test.yaml')
```
Sample output: 
```json
{
  "x" : 3.1415
}
```
### parseCsv
Parse a string to CSV, convert it to JSON and return it
```
$parseCsv('id,name
1,joe')
```
Sample output: 
```json
[ {
  "id" : "1",
  "name" : "joe"
} ]
```
### parseExcel
Parses a base64 data URL to Excel, converts that to JSON and return it
```
$parseExcel('data:;base64,' & $openText('file:upload/test.xlsx', 'BASE_64'))
```
Sample output: 
```json
{
  "Sheet2" : [ {
    "id" : 1,
    "name" : "Joe"
  } ]
}
```
### parseFrontmatter
Parse frontmatter and returns markdown and YAML metadata
```
$parseFrontmatter('---
title: test
---
# heading')
```
Sample output: 
```json
{
  "frontmatter" : {
    "title" : "test"
  },
  "markdown" : "# heading"
}
```
### parseHtml
Open the dashjoin website, parse the HTML and extract all h1 elements
```
$parseHtml($openText('https://dashjoin.com'), '//h1')
```
Sample output: 
```json
[ "<h1 class=\"text-white\">Rapidly Build Apps Driven by Data and AI</h1>" ]
```
### parseJson
Parse a string to JSON and return it
```
$parseJson('{"x":1}')
```
Sample output: 
```json
{
  "x" : 1
}
```
### parseUrl
Parses a URL and return an object describing it
```
$parseUrl('https://dashjoin.com/s?q')
```
Sample output: 
```json
{
  "authority" : "dashjoin.com",
  "defaultPort" : 443,
  "file" : "/s?q",
  "host" : "dashjoin.com",
  "path" : "/s",
  "port" : -1,
  "protocol" : "https",
  "query" : "q",
  "userInfo" : null
}
```
### parseXml
Parse a string to XML, convert it to JSON and return it
```
$parseXml('<x>1</x>')
```
Sample output: 
```json
{
  "x" : "1"
}
```
### parseYaml
Parse a string to YAML, convert it to JSON and return it
```
$parseYaml('x: 1')
```
Sample output: 
```json
{
  "x" : "1"
}
```
### query
run query 'group' on database 'northwind'
```
$query('northwind', 'group')
```
Sample output: 
```json
[ {
  "CUSTOMERS.COUNTRY" : "Argentina",
  "Number of Customers" : 3
} ]
```
### query
run query 'list' on datanase 'northwind' using query parameters limit 1 and offset 3
```
$query('northwind', 'list', {'limit':1, 'offset':'3'})
```
Sample output: 
```json
[ {
  "CATEGORIES.CATEGORY_ID" : 4,
  "CATEGORIES.CATEGORY_NAME" : "Dairy Products",
  "CATEGORIES.DESCRIPTION" : "Cheeses",
  "CATEGORIES.PICTURE" : ""
} ]
```
### queryGraph
run graph query cypher on over all databases
```
$queryGraph('*', 'cypher')
```
Sample output: 
```json
null
```
### read
read the records with primary key 7 from table 'REQUESTS' in database 'sqlite'
```
$read('sqlite', 'REQUESTS', 7)
```
Sample output: 
```json
{
  "ID" : 7,
  "name" : "updated request",
  "submitted" : null,
  "customer" : null,
  "user" : null
}
```
### reconcileEntity
Uses the wikidata query service to reconcile a string to a wikidata id
```
$reconcileEntity('Apple')
```
Sample output: 
```json
[ {
  "id" : "Q312",
  "label" : "Apple Inc.",
  "description" : "American multinational technology company based in Cupertino, California"
} ]
```
### saveTable
save the data (with primary key id) to the test table in the sqlite database
```
$saveTable('Delete All', 'sqlite', 'test', [{'id':1, 'name':'joe'}], 'id')
```
Sample output: 
```json
null
```
### search

```
$search('Fuller')
```
Sample output: 
```json
[ {
  "id" : {
    "database" : "northwind",
    "table" : "EMPLOYEES",
    "pk" : [ 2 ]
  },
  "column" : "LAST_NAME",
  "match" : "Fuller"
} ]
```
### search
run a full text search for 'Fuller'over the EMPLOYEES table in the 'northwind' database. Limit the result size to 5.
```
$search('Fuller', 5, 'northwind', 'EMPLOYEES')
```
Sample output: 
```json
[ {
  "id" : {
    "database" : "northwind",
    "table" : "EMPLOYEES",
    "pk" : [ 2 ]
  },
  "column" : "LAST_NAME",
  "match" : "Fuller"
} ]
```
### setIfAbsent
like update, but only sets fields that are not yet set: update REQUEST 7 in the database 'sqlite' if name not yet set
```
$setIfAbsent('sqlite', 'REQUESTS', 7, {'name':'updated request'})
```
Sample output: 
```json
null
```
### startJob
runs the catalog function 'import' as a background job and returns immediately. Only one job per function runs at a time: starting it again while it is queued or running fails. The job runs with the caller's user and roles; its start, end and status are written to the function's record
```
$startJob('import')
```
Sample output: 
```json
{
  "job" : "import",
  "status" : "started"
}
```
### stats
return database statistics
```
$stats('sqlite', 'REQUESTS')
```
Sample output: 
```json
[ {
  "ID" : "dj/sqlite/REQUESTS/ID",
  "count" : 6,
  "nulls" : 0,
  "countdistinct" : 6,
  "min" : 1,
  "max" : 8,
  "dbType" : "INTEGER",
  "type" : "number",
  "detectedType" : "string"
} ]
```
### streamCsv
open semi-colon delimited file file:upload/test.csv and stream the records into the ETL queue from the foreach expression
```
$streamCsv('file:upload/test.csv', {'withDelimiter': ';'})
```
Sample output: 
```json
null
```
### streamDb
stream the records of the ORDERS table of the northwind database into the ETL queue from the foreach expression
```
$streamDb('northwind', 'ORDERS')
```
Sample output: 
```json
null
```
### streamJson
open file:upload/test.json, locate the array at the JSON Pointer /data and stream the array items into the ETL queue from the foreach expression
```
$streamJson(''file:upload/test.json, '/data')
```
Sample output: 
```json
null
```
### streamXml
open file:upload/test.xml, locate the array at the JSON Pointer /data and stream the array items into the ETL queue from the foreach expression
```
$streamJson(''file:upload/test.xml, '/data')
```
Sample output: 
```json
null
```
### synonym
Computes similarity and distance metric between terms
```
$synonym({'SoundexSimilarity':2}, ['roast'], ['ghost', 'boast', 'hello'])
```
Sample output: 
```json
[ {
  "synonym" : "ghost",
  "term" : "roast",
  "algotithm" : "SoundexSimilarity",
  "value" : 3
}, {
  "synonym" : "boast",
  "term" : "roast",
  "algotithm" : "SoundexSimilarity",
  "value" : 3
} ]
```
### traverse
gets all related records for ORDER 10250 from the ORDER_DETAILS table (via foreign key ORDER_DETAILS.ORDER_ID)
```
$traverse('northwind', 'ORDERS', '10250', 'dj/northwind/ORDER_DETAILS/ORDER_ID')
```
Sample output: 
```json
[ {
  "ORDER_ID" : 10250,
  "PRODUCT_ID" : 41,
  "UNIT_PRICE" : 7.7,
  "QUANTITY" : 10,
  "DISCOUNT" : 0
} ]
```
### traverse
get the related customer for ORDER 10250 from the CUSTOMER table (via foreign key CUSTOMER_ID)
```
$traverse('northwind', 'ORDERS', '10250', 'CUSTOMER_ID')
```
Sample output: 
```json
{
  "CUSTOMER_ID" : "HANAR",
  "COMPANY_NAME" : "Hanari Carnes",
  "CITY" : "Rio de Janeiro",
  "PHONE" : "(21) 555-0091"
}
```
### try
try-catch: calls the first function and returns the result. In case of an error, calls the second function
```
$try( function(){$error('throw')}, function($ex){$ex} )
```
Sample output: 
```json
{
  "message" : "throw"
}
```
### update
update REQUEST 7 in the database 'sqlite'
```
$update('sqlite', 'REQUESTS', 7, {'name':'updated request'})
```
Sample output: 
```json
null
```
### upsert
inserts or updates record in database 'sqlite', table 'REQUESTS'
```
$upsert('sqlite', 'REQUESTS', {'ID': 7, 'name':'updated request'})
```
Sample output: 
```json
null
```
### urlExists
checks if a URL exists
```
$urlExists('https://dashjoin.com')
```
Sample output: 
```json
true
```
### use
When used in conjunction with $eval, allows importing a function from the library
```
$f := $use('f') ~> $eval
```
Sample output: 
```json
"The expression of the library entry"
```
### uuid
Generates a random UUID
```
$uuid()
```
Sample output: 
```json
"2b10beb5-d83d-4733-a67d-b6c5e4315a29"
```
### validate
validates a JSON input against a JSON schema (type, required, properties supported)
```
$validate({'required': ['x'], 'properties':{'x': {'type':boolean}}}, {})
```
Sample output: 
```json
"x is reuqired"
```
### wait
Waits before returning the parameter (server-side equivalent of $sleep)
```
$wait('delayed by 1 second', 1000)
```
Sample output: 
```json
"delayed by 1 second"
```
