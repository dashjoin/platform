# JSONata Expression Reference

In addition to the default JSONata built-in functions ([see Function Library](https://docs.jsonata.org/overview.html)), the following Dashjoin functions are added
(some internal functions are omitted - you can refer to the platform's info page for a full list):

These functions can be classified as frontend and backend functions. Frontend functions run in the browser
and can be used to trigger a screen popup or to set a browser session variable.
Backend functions typically access backend data.
You can mix both kinds in a single JSONata expression tree: an expression that calls a frontend function is evaluated in the browser,
and the backend functions it calls are forwarded to the backend.
See [appendix JSONata](appendix-jsonata.md) for examples. 

## Frontend Expressions

Function | Syntax |  Returns
---|---|---
acceptLegal | $acceptLegal() | Accepts the legal notice (cookie banner) and hides it
alert | $alert(message) | Shows a modal alert message
clearCache | $clearCache() | clears the HTTP cache - can be used in conjunction with expressions that trigger side effects on the backend
confirm | $confirm(message) | Opens a confirm dialog. Returns true if confirmation was given, false otherwise
dialog | $dialog({title, message, alert, schema, value, buttons}) | Shows a modal dialog with title and message and an optional form. The form is a JSON schema (see [Form Widgets](widget-reference.md#form-widgets)) which is pre-filled with value. The result of the call is defined as follows. If the dialog is closed, the result is undefined. If a button {"label": ..., "submit": true} is pressed, the form is checked and the result is the form's values. If any other button is pressed, the result is the button's value (for a string button: the string). Without buttons, the dialog shows OK. If alert is set to info / warning / error, the message is shown as an alert. The parameters inputs, options.alert, and type: submit of earlier versions are still supported
download | $download(content, filename, mimeType?) | Saves content as a file. Content is text, a data URL, or base64 if mimeType is a binary type (e.g. the result of $generateExcel or $openText(url, "BASE_64")). Objects and arrays are saved as JSON
getVariable | $getVariable(key) | Gets the value of the variable key. Note that this is similar to accessing variable.key in the context. The difference is that getVariable will get the last value set whereas variable.key gets the value when the expression started.
log | $log(value) | logs value to the developer console
login | $login(username, password) | Signs in (used on the login page, see [Administration](administration.md)). Returns to the page that required the login
loginWith | $loginWith(provider) | Signs in with an OpenID provider configured in logincfg.json, or with Firebase providers like google or github
navigate | $navigate(url) | points the browser to the URL (e.g. /page/Info)
navigate | $navigate({database, table, pk}) | opens the record page
navigate | $navigate({id, options}) | scrolls the page to the [DOM element with the id](https://developer.mozilla.org/en-US/docs/Web/API/Element/scrollIntoView), options are passed to scrollIntoView. Widgets with a title have the id dj-<title>
notify | $notify(message) | Shows the message at the bottom of the screen
progress | $progress(message) or $progress({message, detail?, value?, max?}) | Shows a progress message during long running operations. If value is set, a progress bar shows how far value is of max (default 100). detail is shown as a second line (e.g. the current item). If progress is called without parameter, or the expression ends, the progress display disappears
prompt | $prompt(message) | Prompts the user for an input. Returns the input or undefined if the prompt is cancelled
refresh | $refresh() | refreshes the screen, i.e. all widgets read their data again
register | $register(email, password) | Creates a Firebase account and sends the confirmation link (login page)
reload | $reload() | reloads the browser page
resetPassword | $resetPassword(email) | Sends a Firebase password reset link (login page)
rest | $rest(path, method?, body?) | Calls a platform REST path (/rest/...) with the user's session (GET by default). Use backend functions where available
setVariable | $setVariable(key, value) | Sets variable key to value. The key value pair then becomes accessible via the context by other expressions
sleep | $sleep(millisecs) | Sleep for x milliseconds
speak | $speak(message, language?) | Text to speech
sse | $sse(aiapp name, [{role, content}]) | Calls the AIApp function called aia with messages. Use only in the AIChat widget's onChat expression
stopSpeech | $stopSpeech() | Stop any text to speech that is still in progress
translate | $translate(text) | Lookup the text in the translation file and return the match for the current locale

## Backend Expressions

The record functions ($read, $update, $setIfAbsent, $delete, $traverse, $incoming) take the record key `pk` as an array with all key columns in order, e.g. `$read("northwind", "ORDER_DETAILS", [10248, 11])`, the same as `pk` in record references (`{database, table, pk}`). A single key may also be passed as a plain value (`$read("northwind", "CUSTOMERS", "ALFKI")`), and the classic form with the key columns as separate arguments (`pk1, pk2, ...`) still works.

Function | Syntax |  Returns
---|---|---
adHocQuery| $adHocQuery(database, query, limit?) | Runs as ad hoc select / read query
all| $all(database, table) | array of all table records
all| $all(database, table, offset, limit, sort, descending, filter) | array of all table records whose columns match the filter key's values
call| $call(function, argument) |   Dashjoin function result
cancelJob| $cancelJob(function) | Cancels the running job of the function at its next check point (a platform function call, $jobProgress, the next row of an ETL). Rows already written stay. false if it is not running
chat | $chat(url, query, messages, tools?, options?, headers?) | Encapsulates API calls to LLMs running at url. Query is the next user message. messages is an array of role / content containing the previous chat interactions. Tools is an array of strings referencing Invoke functions in the function catalog that should be used as tools during the LLM call. Options contains additional LLM parameters like "model": "gpt-4o-mini", etc. Finally, headers works like with the curl function. 
classifyEntities | $classifyEntities([entities], entity-language?, limit?, subclass-depth?) | Reconciles entities and finds common classifications that all entities are an instance of. The parameters are similar to the reconcileEntity function. The subclass depth (default 1) describes the number of superclasses that are included in the results (see [AI & ML Integration](ai-ml-integration.md))
collectMetadata | $collectMetadata(id) | Reconnects database with id and updates and schema changes
create| $create(database, table, object) | ID of the new record
curl | $curl(method, url, data?, headers?) | Full fledged HTTP client. Use header {"Authorization": credential} to reference a credential set defined in functions (e.g. $curl("GET", url, null, {"Authorization": "openai"})). Without an Authorization header, credentials whose urls match the url are sent automatically. Use header {"dj-insert-credentials": [field, ...]} to replace the values of these fields in data (which contain credential names) with the credential secret. Use header {"dj-timeout-seconds": ...} to define a HTTP timeout other than the default of 10s. Use header {"dj-encoding": ...} to encode in UTF_8 (default), BASE_64, ISO_8859_1. Use header {"dj-produces": "text/plain"} to return plain text rather than JSON. Use header {"Content-Type": "multipart/form-data"} to upload files encoded in data URLs in the data object (see Input widget)
delete| $delete(database, table, pk)
djLint | $djLint() | Scans the app for errors and warnings
djRoles | $djRoles() | Returns the roles of the current user
djUser | $djUser() | Returns the current user's name
djVersion | $djVersion() | Returns the platform version information
echo | $echo(any) | Prints the parameter to the log
erDiagram| $erDiagram(database?, format?) | Generate an ER diagram of the database (all databases if omitted). format is dbml (default, for https://dbdiagram.io/d) or mermaid (https://mermaid.js.org/syntax/entityRelationshipDiagram.html)
etl | $etl(foreach, expression, database) | Run an ETL process programmatically. The function requires an expression string. If you want to pass data directly, simply convert the data to a string by using the expression $string(data)
etlSync | $etlSync(source, target, url column) | Compute the files changed since the last run
exec | $exec(executable, arguments, [json, xml, csv, yaml]) | runs the script or executable located in the app's bin folder and optionally parses the output to JSON, XML, or CSV
generateCsv | $generateCsv(data, options) | Converts a table to CSV (for options see openCsv)
generateExcel | $generateExcel(table or map of sheetname to table) or $generateExcel(template, spec, data) | Generates a base64 encoded Excel file. With a template (a url like in openExcel), it fills a copy of the template: spec is the openExcel spec (range or ranges) and data has the shape openExcel returns for it, so $openExcel($generateExcel(template, spec, data), spec) returns data. Only defined names and Excel tables are written: a name of one cell gets its value, a table gets one data row per record (its last data row is copied with formats and row formulas, surplus rows are removed, the totals row and everything below move with the table). Cells with formulas are never written, Excel recalculates them when the file is opened; totals references like Items[[#Totals],[Amount]] are skipped. An ISO date like 2026-11-03 goes into a date formatted cell as a date. Example: $generateExcel("file:upload/expense.xlsx", {"ranges": {"employee": "Employee", "items": "Items"}}, {"employee": "Max", "items": [{"Date": "2026-11-03", "Amount": 129.9}]})
generateXml | $generateXml(data) | Converts data to an XML string
generateYaml | $generateYaml(data) | Converts data to a YAML string
gitCheckout| $gitCheckout() | Checkout and switch to branch
gitCommit| $gitCommit(message, [paths]) | Run git commit and push
gitPull| $gitPull() | Run git pull
gitRestore| $gitRestore(path) | Revert a change
gitStatus| $gitStatus() | Run git status
hmac | $hmac(keyId, message, algorithm?, encoding?) | Signs message with the secret of the Credentials function keyId. algorithm: HmacSHA256 (default), HmacSHA384, HmacSHA512. encoding: base64 (default), base64url, hex. The secret is never returned. Only users with one of the roles of the Credentials function may use it (admin only if it has none). Wrap $hmac in an Invoke function with runas to let other users sign a fixed kind of message
incoming| $incoming(database, table, pk)| [{id: ID of the record where the link originates, pk: ID of the pk column, fk: ID of the fk column}, ...]
index | $index() | Generates a unique row index ID
isRecursiveTrigger | $isRecursiveTrigger() | true if the current expression is called from a trigger expression (trigger calls trigger)
jobProgress| $jobProgress(status?) | In a job: writes the progress status (shown by $jobs() and on the function page) and is a cancellation point: throws if the job was cancelled with $cancelJob. Does nothing outside a job. Unlike $progress, which shows a message to the user waiting for a request, $jobProgress records the status of a background job (see [Running Functions as Jobs](developer-reference.md#running-functions-as-jobs))
jobs| $jobs() | The queued and running jobs: name, function, user, started, state (queued / running), cancelling, status. Non-admins see their own
ls | $ls(url, preview-limit) | Lists all URLs found at url (the URL can also contain filter wildcards like *.txt). preview limit determines how many results are returned in preview mode (defaults to 10). Each entry has url, folder, size, modified and etag. With credentials whose urls match, SharePoint and OneDrive for Business folders are listed via Microsoft Graph (see Credentials in the developer reference)
openCsv | $openCsv(url, options) | Parses CSV at the url and converts it to JSON. By default, CSV is parsed as RFC4180. Options can be provided, where the key is a "with" method like withDelimiter and the value is the argument. Please see the [documentation](https://commons.apache.org/proper/commons-csv/apidocs/org/apache/commons/csv/CSVFormat.html) for more details.
openExcel | $openExcel(url, options) | Parses Excel at the url and converts it to JSON: a map of sheet name to the rows of the sheet. The header is the first non-empty row. Options: sheet (only parse this sheet), parseHeaders (false returns each sheet as is, like the range A1 with headers false), cachedValues (false recalculates formulas instead of using the values stored in the file). Empty cells are null. For tables that do not fit this pattern, range reads a cell range like Sheet1!B3:V80 (or Sheet1!B3:V until the last row) and returns its rows directly. With only the start cell, like Sheet1!B3, the table extends to the right until the first empty cell in its first row and down to the last row. A single cell like Sheet1!B3:B3 returns its value (null if empty). range can also be a defined name (Employee, or Sheet1!Total for a name on one sheet): a name of one cell returns its value, a name of a block reads that block. Or it is an Excel table (Items): its header row and data rows, without the totals row. Items[#Totals] returns the totals row as one record, Items[[#Totals],[Amount]] the value of one of its cells. These structured references are written in English as the file stores them, even if a localized Excel shows them differently (e.g. Items[[#Ergebnisse];[Amount]] in German). Names and tables move with the layout, so templates should use them. With range, headers is true (the first row of the range, the default), false or a list of column names (an empty name drops the column). Records skip empty rows (a row that only has formulas is empty). With headers false, the rows are arrays of cell values as is: empty rows are kept (except at the end), so the index is the position in the sheet, and a start cell extends to the last column that has a value. With transpose: true, the names are in the first column of the range and each further column is a record (an open end like Sheet1!A1:3 reads to the last column). Without range, transpose reads each sheet with the names in its first non-empty column. For files whose layout drifts, find locates the only cell with this label (ignoring case and surrounding spaces, in all sheets or only in sheet) and range is read relative to it: the label is A1, e.g. {"find": "Zelle", "range": "A2:C"} reads the table one row below the label, {"find": "Total", "range": "B1:B1"} the value right of it. The range has no sheet name and defaults to A1; offset: [rows, columns] moves A1, also up or left, e.g. [0, -3]. A label that is missing or found more than once is an error. until ends the table before the first row below its start that has this label in one of its columns ("" ends it at the first empty row; with transpose, the first such column). ranges reads several ranges from the workbook at once: a map of name to range, or to an object with range, find, offset, until, headers, transpose and sheet, e.g. {"machines": "Sheet1!B3:V75", "costs": {"range": "Sheet2!C4:G9", "headers": false}}. It returns a map of name to rows
openJson | $openJson(url) | Parses JSON at the url
openText | $openText(url, encoding) | Parses the url and converts it to a string. Possible encodings are: UTF_8 (default), BASE_64, ISO_8859_1
openWord | $openWord(url) | Extracts the text of the Word document (.docx) at the url: paragraphs, tables (cells separated by tabs), headers and footers. The older .doc format is not supported
openXml | $openXml(url, arrays) | Parses XML at the url and converts it to JSON. In this process, openXml guesses which XML tags need to be converted to arrays and which become simple fields. This process might produce inconsistent results when the XML tree contains lists with single entries. To avoid this, you can optionally pass a list of tag names that must be arrays.
openYaml | $openYaml(url) | Parses YAML at the url and converts it to JSON
parseCsv | $parseCsv(csv, options) | Parses CSV and converts it to JSON (see openCsv)
parseExcel | $parseExcel(base64) | Parses Excel and converts it to JSON (see openExcel). The parameter must be a base64 encoded data URL (RFC 2397)
parseFrontmatter | $parseFrontmatter(markdown) | Parses markdown containing YAML frontmatter metadata
parseHtml | $parseHtml(html, query, xpath/css?) | Parses HTML and selects nodes via CSS or XPath (see https://jsoup.org/cookbook/extracting-data/xpath-syntax)
parseJson | $parseJson(json) | Parses JSON (see openJson)
parseUrl | $parseUrl(url) | Parses a URL into protocol, host, port, path, query, etc.
parseXml | $parseXml(xml, arrays) | Parses XML and converts it to JSON (see openXml)
parseYaml | $parseYaml(yaml) | Parses YAML and converts it to JSON (see openYaml)
query| $query(database, queryId, arguments) |Query result table
queryGraph| $queryGraph(database, queryId, arguments) |Graph query result, specifying the database as * runs a GQL query over all DBs
read|  $read(database, table, pk) | The record
reconcileEntity | $reconcileEntity(entity, entity-language?, limit?) | Uses the wikidata query service to reconcile a string to a wikidata id. The entity is a simple string. The entity language is the language the entity is expressed in (defaults to en). The limit (default 1) determines the number of results returned (see [AI & ML Integration](ai-ml-integration.md))
saveTable| $saveTable(Ignore \| Refresh \| Delete All, database, table, data, pk?) | Allows performing an ad hoc ETL operation (note that createSchema is true)
search| $search(term, limit?, database?, table?) | Searches the databases(s)
setIfAbsent| $setIfAbsent(database, table, pk, object) | like update, but only sets fields that are not yet set
startJob| $startJob(function, argument?) | Runs the catalog function as a background job and returns immediately. Only one job per function runs at a time
stats| $stats(database, table, limit?) | Generate statistics for a database table (type, min, max, count, distinct values, etc.)
streamCsv | $streamCsv(url, options) | Parses CSV at the url and splits it at the record boundaries. By default, CSV is parsed as RFC4180. Options can be provided, where the key is a "with" method like withDelimiter and the value is the argument. Please see the [documentation](https://commons.apache.org/proper/commons-csv/apidocs/org/apache/commons/csv/CSVFormat.html) for more details.
streamDb | $streamDb(database, table) | Streams records from the database table specified
streamJson | $streamJson(url, jsonPointer) | Parses JSON at the url and splits it at the [json pointer](https://datatracker.ietf.org/doc/html/rfc6901) location
streamXml | $streamXml(url, jsonPointer) | Parses XML at the url, converts it to JSON, and splits it at the [json pointer](https://datatracker.ietf.org/doc/html/rfc6901) location
synonym | $synonym({algorithm: threshold}, [terms], [variants], ignoreCase?, ignoreEquality?) | Allows generating synonym table to match keys despite small typos etc. (see [AI & ML Integration](ai-ml-integration.md))
traverse|  $traverse(database, table, pk, fk) | Record(s) related to the current record via the property fk. If fk is a simple column name, fk is an outgoing foreign key and the single related record is returned. If fk is a full property ID like dj/database/table/column, then a list of records from that table that have a fk pointing to the current record are returned
try | $try(function(){...}, function($ex){...}) | Try-catch with the second function being called when there's an error thrown by the first function. If the second function is omitted, the try function returns undefined upon an error
update| $update(database, table, pk, object)
upsert| $upsert(database, table, object) | first tries to create the record, if the record already exists, applies an update by retrieving the keys from the object and calling update
urlExists| $urlExists(url) | Returns true if the url is reachable, false otherwise
use | $use(id) | Reads the library with the given id, and returns the expression. Usually, used to import functions from the library: $f := $use('f') ~> $eval
uuid | $uuid() | Generates a random UUID
validate | $validate(schema, json) | Validates the JSON value against JSON schema. Raises an error if validation fails. Supports type, required, properties, and items keywords
wait| $wait(object, millisecs) | Wait millisecs provided before returning object
