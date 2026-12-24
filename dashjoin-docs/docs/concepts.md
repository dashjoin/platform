# Concepts

Before we dive into the user guide for the platform, this section explains a couple of key concepts.

## Data Model

The Dashjoin low code platform sits on top of one or more databases. These databases can be empty, ready to store application data,
or they can contain an existing schema and data, possibly under the control of other software and systems.
Dashjoin connects to these databases and maps the data using coordinates for each data record:

### Record Coordinates

1. Dashjoin: The first coordinate is the ID of the Dashjoin installation that accesses the database.
2. Database: The unique name of the database containing the record.
3. Table: The table name (unique within the database) of the table containing the record.
4. Record key(s): The unique ID of the record within its table. This might be a list of keys if we are dealing with composite keys, for instance in a relational database.

These coordinates (DJ, DB, TABLE, PK) translate to RESTful URLs:

* Visualizing a record: `https://dashjoin.host.name/resource/DB/TABLE/PK` (with composite keys: `/resource/DB/TABLE/PK1/PK2`)
* API access to the record: `https://dashjoin.host.name/rest/database/crud/DB/TABLE/PK`

### Tables and Columns

Dashjoin organizes data in tables and columns. Columns can be of simple types such as strings, integers, etc., but they can also be complex
JSON documents. Therefore, Dashjoin is able to connect to multiple kinds of databases. Each of these drivers aligns the database specific nomenclature
to the common data model. Therefore a document database's collections become tables, the documents become records and the document fields become columns.

### Primary and Foreign Keys

Each table usually defines one or more primary key columns that uniquely define each record in the table.
In addition, there can be foreign keys in a table that reference another table. This information is crucial for Dashjoin, since it is used to
automatically display hyperlinks between records.

Usually the key information is extracted from the databases by the drivers. However, some databases do not allow
for expressing foreign key information. In this case, the information can be added to the Dashjoin metadata by the user.
This mechanism even allows setting foreign key relationships between databases and even from one Dashjoin system to another.
This does not enable you to run a federated query like you would within a single SQL database. However, Dashjoin
uses this metadata to hyperlink records between databases and logical Dashjoin installations.

## Table and Instance Layout and Navigation

The Dashjoin user interface concept is inspired by the Semantic MediaWiki. The database is thought of as a large linked data cloud. Dashjoin user interface pages can be one of the following types:

1. Record page: Assume the user navigates to the page /resource/DB/TABLE/PK. The system displays a page that corresponds to this record.
2. Table page: Assume the user navigates to the page /table/DB/TABLE. The system displays a page that corresponds to this concept / table.
3. Dashboard page: Assume the user navigates to the page /page/Page. The system displays this page which has no direct related context in the database.

Unless the low code developer specifies otherwise, table and record pages are displayed as follows:

### Default Table Layout

Table pages show

* a pageable, sortable, and filterable data table
* a form to create a new record
* if you are in the admin role, controls to edit the table schema and metadata

Within the data table, any primary or foreign key field links to the corresponding record page, showing the record's label.

### Default Record Layout

Record pages show

* a form to edit the record
* a delete button
* a link back to the table page
* links to any related record (this can either be a foreign key field of the record or records in other tables containing foreign key references to this record's primary key)

The default layout allows the user to easily navigate the data regardless of which specific database it is located in.

### Widgets and Custom Layouts

For each table, the default table and instance layout can be adapted.
A layout is a hierarchy of widgets. Widgets that contain other widgets are called containers.
Every widget has a couple of properties. The chart widget for example, defines which query to visualize.
Layouts are JSON documents which are placed on a 12 column grid, so they adapt to the screen size.
They can be edited with the layout editor in the browser, or as files in Dashjoin Studio.
If no built-in widget fits, you can write your own widget in React (see [Developing a Custom Widget](development-production.md#developing-a-custom-widget)).

## Schema Metadata

We already mentioned that a developer can define foreign key relationships, even if the underlying database does not support this concept.
Dashjoin allows a number of information to be entered about databases, tables, and columns. This data is usually called metadata.
Dashjoin stores this metadata in the built-in configuration database, but this database behaves just like any other database.
Therefore, each database and table are records and their pages behave just like any other page in the system.

## Interacting with the System

So far, we mostly looked at the way Dashjoin organizes and especially how it visualizes information.
This section describes how an application interacts and changes the underlying systems in other ways.

### Create, Read, Update, Delete (CRUD)

A database driver usually exposes CRUD operations to the platform. These operations are used to display data but also
to make changes from the forms displayed in the default layout. Note that, unless configured otherwise, the form shows
an edit element for all columns.

### Running Queries

Besides simple read and browse operations, the underlying databases usually have the ability to run powerful
queries. Dashjoin allows the developer to design such queries and save them in the query catalog.
These queries usually drive table and chart displays on customized layout pages and dashboards.
Note that queries can also be used to run delete or update operations and that they can also be parameterized.

### Executing Functions

Apart from changing data in databases, Dashjoin can call functions on the backend. You can think of a function
as a small pre-built and configurable service. Examples for function types are sending email or making a REST call.
These can be instantiated in a system as "sendGmail" and "getStockPrice" by using the function type and providing the required configuration.
These functions can then be used by active page elements such as buttons.

### Evaluating Expressions

Expressions are small programs that can be used to configure widgets on a page.
The display widget for instance can display texts on the UI. The text to display is computed
by an expression. This expression can for instance call the stock market function on the backend, and do some additional
JSON transformation on the results before displaying the data.

You can think of the expressions being the glue between widgets on the top and queries, CRUD and functions on the backend:

<table>
<tbody>
  <tr><td colspan="3">Widget</td></tr>
  <tr><td colspan="3">Expression</td></tr>
  <tr><td>CRUD</td><td>Function</td><td>Query</td></tr>
</tbody>
</table>

## Expressions

Expressions are small programs that can be used to:

* configure widgets on a page (the most common case)
* save an expression with an Invoke function
* attach triggers to database tables

This section describes the expression language's syntax and semantics as well as the built-in Dashjoin keywords.

### JSONata

Expressions use the well established JSON query and transformation language [JSONata](https://jsonata.org/).
The [JSONata exerciser](https://try.jsonata.org/) shows three sections:

* the context data (this usually is the record you are browsing on the user interface)
* the expression
* the expression result

The [JSONata documentation](https://docs.jsonata.org/overview.html) explains the language, the operators, as well as which built-ins are available.

### JSONata Function Library

When you write larger blocks of JSONata code, you'll probably find yourself in a situation where you want to structure your code
by defining reusable functions. The JSONata function library allows you to do just that. 

#### Defining a Function

For the sake of simplicity, we will look
at a function to add two numbers:

```json
{
    "ID": "add",
    "description": "add test",
    "expression": "function($a, $b){$a+$b}",
    "tests": [
        {
            "description": "basic",
            "context": "$ context for the function - unused in this example",
            "parameters": [
                1,
                2
            ],
            "expected": 3
        }
    ]
}
```

The function definition is provided in the expression field. Tests are optional and allow you to define the parameters,
the function is tested with along with the expected outcome. Note that you can also pass another function as a parameter by
providing "function (...) { ... }" as a parameter. If the parameter contains a function string, the platform parses it and passes
the function instead of the string.

#### Using a Function

To use a function elsewhere in the code, you need to read the library and pass it to the eval function as follows:

```
(
  $add := $use('add') ~> $eval;
  $add(1, 2)
)
```

### Expressions in the Browser

Expressions in widgets are usually evaluated on the backend.
If an expression calls a client function like $navigate, $notify, $setVariable, or $dialog,
it is evaluated in the browser, and any other function it calls (e.g. $read) is forwarded to the backend.
Please refer to the [JSONata Expression Reference](jsonata-reference.md) for the list of client functions.

JSONata is the only expression language in layouts. Earlier versions also allowed writing expressions in JavaScript
(starting with the line "// JavaScript"). This is no longer supported, since evaluating code stored in layouts is a security risk.
Rewrite such expressions in JSONata, or move the logic into a [React widget](development-production.md#developing-a-custom-widget).

### JSONata in Widgets

Expressions are provided as widget parameters via the layout editor.
The result is used depending on the widget and the expression field. The if parameter, for instance, expects a Boolean value in order to determine whether to show the widget or not. The display widget simply displays the expression result.
Consult the widget reference for information about your use case.

Every time an expression is evaluated (e.g. by pressing a button or in order to render a display widget),
a context is passed to this expression for processing. This section describes what this context looks like
under different circumstances.

#### Record Page Context

If expressions are run on a record page, the context is structured as follows:

```text
{
  database: the database the record is in
  table: the table the record is in
  pk: the key of the record: an array with the values of the key columns
  loc: location information about the current page
  user: the ID of the user that's currently logged in
  roles: the roles the user is in
  email: the user's email address
  locale: the user's locale
  href: the current URL
  width: window width in pixels
  breakpoint: the screen size: xs, sm, md, lg, xl, or 2xl
  theme: current theme (light / dark)
  value: the current record
  variable: the session variables (see below)
  form: data entered via a form (see below)
  selected: selected table rows if used in table actions (see below)
  context: result of the expression in the html / markdown widgets (see below)
  widget: the parameters inside a reusable config/widget layout (see the widget reference)
}
```

The fields width, breakpoint, and theme follow resizing and the dark mode switch, so expressions like
`"if": "breakpoint in ['lg', 'xl', '2xl']"` or `"if": "theme = 'dark'"` are evaluated again when they change.

Layouts created with earlier versions use pk1 (the first key column) instead of pk. This is still supported.

#### Table Page Context

On table pages, the context looks like this:

```text
{
  database: the database the record is in
  table: the table the record is in
  loc: location information about the current page
  user: the ID of the user that's currently logged in
  roles: the roles the user is in
  email: the user's email address
  locale: the user's locale
  href: the current URL
  value: schema information of the current table in JSON Schema format
  variable: the session variables (see below)
  form: data entered via a form (see below)
  selected: selected table rows if used in table actions (see below)
  context: result of the expression in the html / markdown widgets (see below)
}
```

#### Dashboard Page Context

Dashboard pages provide the following context:

```text
{
  loc: location information about the current page
  user: the ID of the user that's currently logged in
  roles: the roles the user is in
  email: the user's email address
  locale: the user's locale
  href: the current URL
  variable: the session variables (see below)
  form: data entered via a form (see below)
  selected: selected table rows if used in table actions (see below)
  context: result of the expression in the html / markdown widgets (see below)
}
```

Inside a container with foreach, value is the respective item.

#### Session Variable Context

The user interface can store session variables. Note that these variables live for the browser session
and are lost once the user logs out of Dashjoin. A variable can be set from any expression
using the "setVariable" JSONata function, by the variable widget, or via URL parameters (/page/x?manager=5).
Therefore, calling setVariable("x", 1) will cause the expression context to be:

```json
{
  ...
  "variable": {
    "x": 1
  }
}
```

Every widget whose expression or query arguments use a variable is evaluated again when the variable changes.
This is how widgets on a page communicate with each other: a button sets variable.manager, and a table showing the reports
of variable.manager follows. After changing data, call $refresh() so all widgets read their data again.

The session variables start as a copy of the UI settings (see [Administration](administration.md#ui-customizations)).
Therefore, every setting is readable as variable.name, and $setVariable changes it for the session, e.g. a home page per role
in the on-login expression: `$setVariable('homepage', 'sales' in roles ? '/page/sales' : '/page/Home')`.

Example: [dashjoin-demo: ref-variables.json](https://github.com/dashjoin/dashjoin-demo/blob/main/model/page/ref-variables.json)

#### Form Context

Several widgets allow adding form elements (see [Form Widgets](widget-reference.md#form-widgets)).
If a number form element with name "y" has the value 2 and the form is submitted, the context is:

```json
{
  ...
  "form": {
    "y": 2
  }
}
```

#### Table Action Context

The table widget allows selecting rows and running actions on them. If a table action is run, these rows
are added to the context as follows:

```json
{
  ...
  "selected": [
    selected row 1,
    ...
    selected row n
  ]
}
```

#### HTML and Markdown Context

The markdown and HTML widgets allow using string template syntax like `${a.b}` to include
values from the context. The values are inserted as text, so data never adds markup or scripts to the page. These widgets allow adding the result of a custom expression to the context
which is then passed as:

```json
{
  ...
  "context": result of the expression in the html / markdown widgets
}
```

### JSONata in Invoke Functions

The Invoke function allows you to wrap an expression as a function.
The context is passed as the function parameter and the result is returned to the function caller.
Consider the following example of a Invoke function "geturl":

```json
{
  "ID": "geturl",
  "djClassName": "org.dashjoin.function.Invoke",
  "expression": "$openJson($).parse.some.value"
}
```

This function opens JSON from a URL, performs some computation with the file contents and returns the result.
The URL is passed via the context and is referenced via dollar being the parameter of openJson.

Now we can call this function as follows:

```text
$call("geturl", "http://example.org/test.json")
```

In this case dollar evaluates to the string "http://example.org/test.json".

### Running Invoke Functions as a Role

By default, the expression of an Invoke function runs with the roles of the user calling the function.
Consequently, the user needs the role required to call the function as well as the roles required by
any database, table, query or function the expression accesses.

The optional "runas" field changes this. Consider the following function "log":

```json
{
  "ID": "log",
  "djClassName": "org.dashjoin.function.Invoke",
  "expression": "$create('db', 'log', $)",
  "roles": ["authenticated"],
  "runas": "admin",
  "type": "write"
}
```

Any authenticated user can call this function and append a record to the log table,
even if they have no read or write access to the table itself. Note the following:

* "roles" is still checked against the caller's own roles
* while the expression runs, the caller's roles are replaced by the runas role, i.e. the user does not keep their other roles (a user with the admin role calling a function with runas "log-writer" loses admin within the expression)
* any function called from the expression via $call also runs with the runas role
* only admins can edit the function catalog and set runas

A function with runas grants its role to everybody who is allowed to call it.
It is therefore crucial that the expression only performs the specific operation it was designed for.
Never let the caller control what the elevated expression does:

* do not use database, table, query or function names passed as arguments. An expression like `$create($.db, $.table, $.record)` allows the caller to write to any table the runas role can write to
* never pass arguments to $eval or similar functions. An expression like `$eval($.expression)` allows the caller to run arbitrary code with the runas role
* use arguments only as data, e.g. the record to insert into a fixed table, and validate them if necessary

Compare the following expressions:

```text
safe:   $create('db', 'log', {'message': $.message})
unsafe: $create('db', $.table, $)
unsafe: $eval($.expression)
```

### JSONata in Triggers

Triggers allow evaluating expression before or after a write operation on a table.

In this case, the context is defined as follows:

```text
{
  user: name of the user on whose behalf the trigger is called
  command: create, update or delete
  database: CRUD on this DB
  table: CRUD on this table
  search: primary keys of the record, set for delete and update
  object: object to create or fields to update, set for update and create
}
```

The expression is defined with the table.

The result is ignored, unless the trigger function returns the following result:

```text
{
  "setObject": the object for the create or update call will be replaced by this object
}
```

This mechanism allows setting default column values or removing keys for columns that should
not be changed. You can also use the djRoles function to change the trigger behaviour based on the user role.

In order to abort the update, create, or delete operation, you can use the "error" function.
