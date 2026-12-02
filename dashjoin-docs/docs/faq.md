# FAQ

* **How can I edit a page that hides the toolbar?** Usually, you toggle the edit mode via the pen icon in the toolbar. If a page hides the toolbar (via its `frame` setting, or under the classic URL /full/Pagename), press Alt + Shift + E (Option + Shift + E on a Mac) to enter edit mode. The shortcut works on every page for administrators.

* **The [Dashjoin Demo Application](https://github.com/dashjoin/dashjoin-demo) contains some interesting examples. How can I apply them to my application?** You can either locate your application on the file system and copy an example page there or you can look at the page in order to see which settings to add in the layout editor dialogs (e.g. a JSONata expression).

* **I have an object with special characters in the field names (e.g. a SQL query result). How can I access this field in JSONata?** In [JSONata](https://docs.jsonata.org/simple#navigating-json-objects), field names can be escaped using back-ticks (`), for example: ``value.`ORDER ID` ``.

* **How can I dynamically customize the forms in the button and variable widgets?** In Dashjoin Studio, you have the option to compute the schema you would normally define statically in the layout via the schemaExpression widget field.

* **Can I show a form field conditionally?** Yes, using the oneOf keyword of JSON Schema. Each branch names its value of a discriminator field with const.
The form shows the discriminator as a select over the branches, and the fields of the branch that matches the selected value:

```json
{
    "widget": "button",
    "onClick": "form",
    "schema": {
        "type": "object",
        "properties": {
            "type": { "type": "string" }
        },
        "oneOf": [
            { "title": "Circle", "properties": { "type": { "const": "circle" }, "radius": { "type": "number" } } },
            { "title": "Square", "properties": { "type": { "const": "square" }, "side": { "type": "number" } } }
        ]
    }
}
```

Only the fields of the selected branch are required and submitted.

* **How can I use values from the database in the edit, button and variable widgets?** This can be achieved by specifying an expression to compute the options array. The expression can evaluate to a simple array, or an array of objects containing the value (option value in the form) and label (UI option name) keys.
If the field holds the key of a record, you can also use ref instead (e.g. "ref": "dj/northwind/EMPLOYEES/EMPLOYEE_ID"), which shows the records' labels and searches the table while typing.

```json
{
    "widget": "button",
    "onClick": "form.field",
    "schema": {
        "type": "object",
        "properties": {
            "field": {
                "widget": "select",
                "options": "$all('northwind', 'EMPLOYEES').{'value': EMPLOYEE_ID, 'label': LAST_NAME}"
            }
        }
    }
}
```

* **Are SQL stored procedures supported?** Yes, simply use 'exec proc' or 'call proc(par)' as the query, depending on the SQL dialect used by your DB. In case a stored procedure has multiple result tables, the $query function returns them by wrapping them in a top level object.

* **How can I access a SQL Server stored procedure output variable?** This can be done on the query level as follows:

```sql
DECLARE @res INT;
exec dbo.sp @res output;
select @res;
```

* **Why am I getting the error: "User does not have the role required to read table page in database config" after logging in?** When the UI renders a page, it needs to get the page layout from the backend. Like with any other call, the user's credentials are checked. This error indicates, that the user is known to the system, but gets assigned insufficient roles to access this information in the config DB. To fix this, you can either assign the user the correct role in the IDM or you can provide read access to the config DB to the user's role (this is done on the System Configuration page).

* **Does the platform cache results?** Layouts, table metadata, and records are cached by the browser UI and read again when the data is changed via the UI or when $refresh() is called.
Query and expression results of a widget are fetched every time the widget is shown, unless the widget sets "cached": true. In this case, the results are reused for five minutes.

* **How can I download data from the platform?** Use the $download(content, filename, mimeType?) function in a client side expression, e.g. in the onClick of a button. Text is saved as is, objects and arrays as JSON:

```
$download('Hello, world!', 'hello world.txt')
```

* **How can I download binary data such as PDFs or images?** This works like the regular download. You usually have a JSONata expression that loads the data in the backend. You can use $openText(url, "BASE_64") or $generateExcel(...) to get a base64 encoded representation. If you pass a binary mime type, $download decodes the base64 content. This example downloads a small Excel file:

```
$download($generateExcel([{'x': 1}]), 'download.xlsx', 'application/vnd.openxmlformats-officedocument.spreadsheetml.sheet')
```

* **On the table page, my primary key column is not on the very left and I need to scroll right to get to the instance page link. How can I change this?** The default layout uses the native column order defined in the database. This order is used for the overview table as well as for the forms on the instance pages. Enter the layout editor and change the order of the columns of the table widget. You can also remove columns there. On the record page, you can change the order of the fields of the edit form the same way.

* **How can I format dates or currency in tables?** On table pages, dates and numbers are shown in the user's locale. In addition, the schema option of the table and display widgets allows setting a format per column, e.g. `"schema": {"properties": {"salary": {"format": "currency:EUR"}, "born": {"format": "date"}}}` (see the [display widget](widget-reference.md#display)).

* **Why does the browser not show changes performed via an expression called from a button?** Call $refresh() at the end of the expression if it makes changes to the database. This makes all widgets read their data again.

* **The display widget shows an object as a key-value list. Can I transpose the object such that it is displayed as a two column table with columns key and value?** This can be done using the following JSONata transformation. For each object key, we create an object where key is the current key and value is the key lookup. This array of objects is then shown as a table.

```javascript
value.(
    $x := $;
    $keys($).{"key": $, "value": $lookup($x, $)}
)
```

* **How can I determine whether it makes sense to define a foreign key on a given column?** In some data integration scenarios, it may not be clear
whether a column is a good candidate to reference a primary key. Some keys might match, others won't. You can use the following piece of
JSONata code to determine to which degree the values intersect. We first get the table data and project the column. The intersection
is computed using a JSONata filter which only includes the values in the other array.

```javascript
(
  $t1 := $all("db1", "table1").column1;
  $t2 := $all("db2", "table2").column2;
  {
    "count1": $count($t1),
    "count2": $count($t2),
    "intersect": $count($t2[$ in $t1])
  }
)
```

* **Can I trigger a git pull of the App in production without a restart?** You can run $gitPull() as a function or on the Dashjoin Notebook.

* **Can I call the OpenAI APIs from Dashjoin?** Yes. The recommended way is to configure the model in the AI Assistant and use the AIApp function or the $chat function (see [Functions](developer-reference.md#aiapp), the [JSONata Expression Reference](jsonata-reference.md) and the [AI & ML chapter](ai-ml-integration.md)). If you need direct access to the raw API, you can register the following function (replace your API key accordingly) and call it. Alternatively, use the RestJson apiKey option (username: Authorization, password: Bearer YOUR-API-KEY) so that the key is stored in the encrypted password field rather than in the headers:

```javascript
{
    "djClassName": "org.dashjoin.function.RestJson",
    "ID": "openai",
    "type": "read",
    "method": "POST",
    "contentType": "application/json",
    "headers": {
        "Authorization": "Bearer YOUR-API-KEY-HERE"
    },
    "url": "https://api.openai.com/v1/chat/completions"
}
```

```javascript
$call("openai", {
  "model": "gpt-4o-mini",
  "messages": [{"role": "user", "content": "Say this is a test!"}],
  "temperature": 0.7
})
```

* **I have a table with a unique column which is not the primary key, can I ETL into this table from a datasource which only contains this key and not the primary key?** Yes, you can lookup a record using the $all function. Let's consider the following example from the northwind database, where employee names are given with an email address, but not the employee ID. We can use the $all function to retrieve the record by last name and project the id which is then merged into the original record. Note that this runs one query per row. Alternatively, you can create a lookup table (unique2key), store it in a variable, and use $lookup to get the primary key to merge.

```javascript
[{"id": "Davolio", "email": "davolio@example.org"}, {"id": "Fuller", "email": "fuller@acme.org"}]
  .$merge([
    $, 
    {"EMPLOYEE_ID": $all("northwind", "EMPLOYEES", null, null, null, false, {"LAST_NAME": id}).EMPLOYEE_ID}
  ])
```

```javascript
(
  $input := [{"id": "Davolio", "email": "davolio@example.org"}, {"id": "Fuller", "email": "fuller@acme.org"}];
  $unique2key := $all("northwind", "EMPLOYEES").{LAST_NAME: EMPLOYEE_ID};
  $input.$merge([$, {"EMPLOYEE_ID": $lookup($unique2key, $.id)}])
)
```

* **I need to ETL from an API that has a rate limit. How can I throttle my requests?** You can use the wait function in your JSONata expression (server-side equivalent of sleep): Let's assume $openJson(url) is called on several array elements. Simply change it to $wait($openJson(x), 1000) to introduce a 1 second delay after each call.

* **How can I realize an audit log that keeps track of all changes to a table?** You can define a triggers for create, update, and delete operations on the table that must be audited. Create an audit log table with the following columns: autoincrementing ID, user, timestamp, operation, and payload. The trigger `$create("db", "audit", {"timestamp": $now(), "user": user, "operation": "update", "payload": $})` will log changes to the table.

* **Can I compute the homepage based who is logged in?** Yes, you can use the on-login expression and do some computation based on the email and user context values. The result can be fed into the setVariable function: `$setVariable("homepage", some computation using user or email)`.
Alternatively, in the properties for the tenantUser, you can set homepage to the desired value or in dj-role do the same for all users in a role.

* **Can I initialize a SQL database with schema and data?** Yes, in Dashjoin Studio, you can add SQL scripts containing create table and other DDL statements to your database:

```
{
    "ID": ...,
    "djClassName": "org.dashjoin.service.SQLDatabase",
    "initScripts": [
        "upload/init.sql",
    ],
    ...
```

These scripts are run when the database is connected. To setup a DB schema, you can use:

```
CREATE TABLE IF NOT EXISTS MY_TABLE(ID INT PRIMARY KEY, ...)
```

Of course you can also use SQL insert statements to load data. 
Furthermore, the H2 database (select it using the JDBC URL jdbc:h2:mem:...) offers a CSVREAD function.
This way, you can present static data to the user via SQL while being able to have a CSV version of the data as part of the app.

```
DROP TABLE IF EXISTS TEST;
CREATE TABLE TEST (ID INT PRIMARY KEY, NAME VARCHAR(255)) AS SELECT * FROM CSVREAD('dashjoin-demo/upload/test.csv');
```

Note that the CSVREAD function uses the working directory and not the app home directory. Therefore, we also append the app name, "dashjoin-demo" in this example.

* **Can I define a JSON database column to be an array of foreign keys?** Yes, using Dashjoin Studio, you can define the column metadata as follows:

```
"ID": "dj/pg",
...
"tables": {
    "test": {
        "properties": {
            "arr": {
                "type": "array",
                "items": {
                    "ref": "dj/northwind/CUSTOMERS/CUSTOMER_ID",
                    "type": "string"
                }
            }
        }
    }
}
```

Using the following create table statement and insert JSONata statement, the record in the test table shows links to the customer table.

```
create table test (id int primary key, arr jsonb)
$create("pg", "test", {"id":1, "arr": ['BLAUS', 'ALFKI']})
```

* **On a page, can I programmatically scroll to a certain widget?** Yes. All widgets that specify a title get the DOM id "dj-" + widget.title. Note that you can also use spaces as the title in case you do not want to display a widget title. The following client side expression scrolls the widget into view:

```
$navigate({
  "id": "dj-mytitle",
  "options": {"behavior": "smooth"}
})
```

The options are passed to [scrollIntoView](https://developer.mozilla.org/en-US/docs/Web/API/Element/scrollIntoView) and can be left out. The expression can also be used in the page's onRender expression to scroll to the widget when the page opens: $navigate waits until the widget is shown.

* **How can I process a DB CLOB in JSONata?** DB BLOBs and CLOBs are converted to byte arrays which cannot be processed with JSONata. You can use the openText function and pass the CLOB as the first parameter, along with the respective encoding: $all('northwind', 'EMPLOYEES').$openText(PHOTO, 'ISO_8859_1')

* **How can I avoid getting JSON keys with the table name when running a SQL query?** When you run a select query, the JSON keys are table.column in order to avoid name collisions when tables are joined. For some databases (e.g. PostgreSQL), you can use "select col as name ..." in order to choose a simpler name. Note that "select table.col as col ..." has no effect. You can either change the keys with a subsequent JSONata expression or you can change the projection to an expression like "select number+0 as name ..." or "select concat(string, '') as name ..."
