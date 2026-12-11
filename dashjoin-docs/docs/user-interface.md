# User Interface

This section explains all Dashjoin user interface pages in more detail.

## Universal Database Frontend

Dashjoin offers an intuitive default visualization for any kind of data. 
[Click here](https://www.youtube.com/watch?v=zXXtR9zSOXs) for a demo video.
It features the following building blocks:

### Default Visualization of Tables

Unless specified otherwise using the layout editor, all table pages show two elements. First, we have a table showing the database table contents.
It pages, sorts (click a column header), filters (one input per column below the header), lets you pick the columns shown,
and exports the filtered rows as CSV. Selected rows can be deleted.
Any primary or foreign key displays a link to the corresponding record page, using the record's label (see below).
Second, the page shows a form for creating a new table record. The form is configured using the table metadata the system collected from the database.
In case you are a system administrator, you will see two more sections, "Column Metadata" and "Table Metadata", which are explained in the section on data definition operations below.

The column filters use the following syntax: on text columns, a plain value matches values containing it (ignoring case);
on numbers, dates, keys and choices, it matches equal values. `Ber*` and `B?rlin` use wildcards (`*` any characters, `?` one character, ignoring case),
`=Berlin` matches exactly, and `>5`, `>=5`, `<5`, `<=5`, `<>x` compare values (the space after the operator is optional). `~ text` (contains) still works.
Columns that show a record label instead of their key (a foreign key, or the first key column of a table with a `dj-label`) match values and patterns against the label,
e.g. `ernst` finds the customer "Ernst Handel"; `=ERNSH` and comparisons still apply to the key.
Database tables run all filters on the server, together with sorting and paging.

### Default Visualization of Records

The record page also has two elements. First, there is a form allowing to update and delete the record. The form is almost identical to the create form on the table page. The only exception is that it is not allowed to change primary key columns. If you would like to do this, you need to delete and re-create the record using the new key. Second, the page has a widget showing links to the table page and all related records. Note that records are related if a key in the record points to another record or vice versa.

### Search Page

Dashjoin offers a powerful search capability of the underlying databases. When you enter a search term in the toolbar, the search is federated to all registered databases and the result page shows the combined result:
a link to the record matching the search, the table the record is located in, the column that matched, and the matching value.

Above the results, chips allow narrowing down the search: "Everywhere", the databases with matches, and the tables of the chosen database.
A chosen database or table is searched on the server again, so you get all of its matches, while the global search stops at 100 matches.
The scope is part of the URL, for instance /search/smith?database=northwind&table=ORDERS.

In order to boost performance, Dashjoin pushes down the search queries to the underlying databases if possible.
Therefore, depending on the database, the search might match keywords slightly differently:

* SQL databases perform a case insensitive contains operation (i.e. "My Test String" would match the search term "test")
* Firestore performs a case sensitive starts with operation (i.e. "My Test String" would match the search term "My" but not "test")
* The default implementation behaves like SQL

## Data and Database Management

In Dashjoin, it is possible to register multiple databases. This section lists the supported management operations for these databases.

### Database Dashboard

The database dashboard (the gear icon in the toolbar) shows the databases known to the system and allows registering new databases. The table displays some core information about each database, the connection status as well as the number of tables detected.
To register a new database, use the "Connect a New Database" form and first select the database type. Depending on your choice, the respective connection options appear. Once you connect, Dashjoin will collect the database metadata and immediately make the new database ready for searches, queries, and browsing.

Select databases in the table to run one of the following actions on them:

* Refresh: recollects the metadata. This is useful if the underlying schema was changed by another application
* Delete: disconnects from the database and deletes the connection information. No data is deleted in the database

The table also provides a link to the individual database.
On the page of a database instance, you can edit the connection parameters.
Saving the form will re-connect the database and pick up any schema changes
that were performed by other applications.

You can also specify the roles that are allowed to read and write to the database. Note that by default, the admin role has access to all tables.

If you would like to exclude certain tables from being accessible via the platform, you can add their names in the excludeTables field in the database's JSON file in the model folder as follows:

```json
  "excludeTables": ["table1", "table2"],
```

### Data Definition Operations

The database page offers a "Database Management" section for administrators. It lists the tables of the database, and the "Create Table" form below
creates a new table. Besides the table name, you can enter a title, a comment, and a label (see below). The new table will contain two columns:

* ID: a numeric primary key
* name: a generic string describing the record

Select a table in the list to edit it in a dialog or to delete it.
Attention: deleting a table is a permanent operation. Editing a table offers several options which are explained in the following sections. You can change the table name. This change is performed on the underlying database (e.g. a rename table operation on an SQL database).

Following the link to an individual table offers two sections in addition to the normal table display:

* Column Metadata lists the columns of the table. You can create, edit (e.g. rename), and delete columns there. Attention: deleting columns is a permanent operation
* Table Metadata makes the table operations (e.g. renaming or deleting the table) available from this page also

These operations require a database that allows changing its schema (for instance, not an in-memory database).
Besides renaming columns, other options are available which are explained below.

### Upload

The database management section also allows to upload data from multiple files to the current database. The following file extensions are supported:

File|Extension|Table Name|Column Name|Suggested Data Type|Suggested Primary Key
---|---|---|---|---|---
Comma separated UTF-8 format as defined by [RFC 4180](http://tools.ietf.org/html/rfc4180)|.csv|File name before extension|First row|Guess by inspecting the data|First unique column
Microsoft Excel|.xlsx|Sheet name|First row|Guess by inspecting the data|First unique column
SQLite database|.sqlite|From database|From database|From database|First unique column
JSON table|.json|File name before extension|First row|Guess by inspecting the data|First unique column
Model folder upload to config DB|-|-|-|-|-|

The system allows you to choose multiple files, collects all tables and columns from them, and displays a preview of all tables with their first rows. The table above shows how the system determines table and column names as well as the primary key and column types. You cannot change the table and column names in this display. If you would like to change them, abort the process, change the source file, and repeat the upload process.

Depending on the tables to be uploaded, there are two modes. If one of the tables exists already, we enter the append / replace mode. This mode requires the structure of all tables to match the existing tables. You cannot pick column types or primary keys in this mode. You can then decide to append the data to the existing data or to replace the existing data. Attention, replacing the data will delete the data currently stored in these tables permanently. You therefore have to confirm this operation by entering "delete contents".

If none of the tables exist, we enter the create mode.
The preview does allow changing the primary key and column types. The suggested values are guesses based on the data and must be double checked by the user.

### Column Operations

The operations on columns can be grouped into two categories. First, changing the name and / or datatype results in the underlying database to be changed (i.e. using an alter column command on SQL databases).

Second, editing primary and foreign keys are changes on the metadata level only, since not all databases support these concepts. You can specify a column to be part of the primary key of the table (pkpos: its position in the key, starting with 0). A column can also be defined to be a foreign key by entering the corresponding linked primary key (ref). Note that it is possible to define references not only within the same database but also to other databases. Setting foreign key references causes the foreign key column to display links to the related record and vice versa.

### Complex Column Types

Certain databases support storing arbitrary JSON data in a column. In this case, it is not possible to
retrieve the required schema information in order to display a proper form for data entry.
In this situation, you can use Dashjoin Studio to enter a complex schema via a text editor.
A JSON column defaults to type "string". In the column editor, you can change this type to "object" or "array".
Open Dashjoin Studio, and locate the change. You can enter a schema - for instance for a coordinate type - as follows:

```text
    "tables": {
        "mytable": {
            "properties": {
                "mycolumn": {
                    "type": "object",
                    "properties": {
                        "x": {
                            "type": "integer"
                        },
                        "y": {
                            "type": "integer"
                        }
                    }
                }
            }
        }
    }
```


### Table Label

Besides changing the table name, you can enter a label (dj-label) and triggers.
The label defines how the system should display a record in the following scenarios:

* the title of the record page and the browser tab
* in the autocomplete dropdown when editing a foreign key field
* when displaying the label of a hyperlink pointing to the record, for instance in table cells and query results

This feature is important when a table uses an artificial or non-descriptive primary key like a number or a UUID. By default, the system uses the key in the scenarios above, leading to unreadable and unintuitive displays. In this situation, the label can be changed to a template string with the template variable referencing other more descriptive record columns. For instance the table PERSON could define a label `${LAST_NAME}` or even `${LAST_NAME}, ${FIRST_NAME}` in order to display meaningful and user readable information rather than numbers or UUIDs.

A table without a label is labelled by the first column it has from the UI setting label-columns
(by default: name, title, label, reference). If the table has none of these columns, the key is shown.
Set label-columns to an empty list to always show the keys.

Note that the user interface loads the labels in one request per table whenever a page shows links to records.

### Table Triggers

Dashjoin offers create, update, and delete operations for each table. A trigger can be installed on each table that reacts before or after these operations, resulting in six trigger configurations.
A trigger is an expression that is evaluated in the respective case. This following context is passed to the expression:

* command: one of create, update, or delete
* database: the database being modified
* table: the table being modified
* search: a map with the record's primary keys
* object: the record to the created or the fields to be updated

Please see the section on expressions for more details.

### Table and Column Comment and Title

Dashjoin extracts the technical metadata from the databases. The editor allows you to add a comment for tables and columns in order to document the data model.
The table title is used when displaying a link to the table. Likewise, column titles are used in CRUD forms and the show all records table columns.

## Query Catalog and Editor

The query catalog allows you to save queries that are used by other parts of the application. Usually, these are chart and table widgets that display query results. The catalog allows you to manage queries in a central place, reuse them across the application and define important metadata about parameters and access control.
[Click here](https://www.youtube.com/watch?v=yxjE8GgXtfo) for a demo video.

### Query Catalog Page

The query catalog page (the clock icon in the toolbar) shows a list of all defined queries. Select queries in the list to run or delete them.
Below the list, there is a form for entering a new query. The form has the following fields:

* ID: this is a unique identifier to reference the query (e.g. from a chart widget)
* type: queries can have type read and write indicating whether the running the query will make changes to the underlying database
* roles: defines which roles are allowed to run the query
* database: this field is set by the query editor as shown below and defines which database is used in the query editor (note that the application can later run a query on other database with the same schema)
* arguments: queries can be parameterized using arguments (see the section below for more details)
* query: allows making manual edits to the query. For read queries, "Edit visually" opens the query editor dialog. OK in the dialog sets the query and the database

![Features of the Query Editor](assets/features.png)

### Features

* Graphically build queries in an Excel-like fashion, starting from a database and a table
* Add columns and join tables via point and click
* Reorder columns using drag & drop, sort by clicking a column header
* Apply where filters by typing a condition (e.g. `> 5`, `in (...)`, `like 'A%'`) or by picking one from the column menu (equals, one of, between, empty, ...)
* Aggregate / group results right in the data table
* Rename and remove columns, select distinct rows
* Manual query edits are possible as well: edit the SQL and run it with Ctrl + Enter
* Undo / redo
* Download results as CSV

### Supported Query Constructs

The editor supports a wide range of features of the query language, namely any kind of table join, aggregation and filter.
It is possible to add advanced constructs such as a subquery or a call to a user defined function or stored procedure to the query by editing the SQL text.
In this case, the query editor displays the query result but no longer allows making changes to the query via the UI controls.
The reason is shown in the editor, and the SQL stays editable as text.
You can return to the last supported query via the undo button.

### Result Size

During the process of writing the query, we limit the results to 1000 rows.
Use the limit text field to set an explicit query limit. Once, the limit is set, it overrides the default of 1000 result rows.

### Query Parameters

The query catalog page allows defining query parameters. Each parameter consists of the following information:

* key: this is the parameter name that allows the query to reference the parameter using `${key}`
* type: defines the datatype of the parameter
* sample: this is the value that will be used in the query editor

Consider the following example that searches for persons with a certain name older than a given age:

```sql
select * from PERSON where NAME=${p_name} and AGE>${p_age}
```

This query has the string parameter p_name and the integer parameter p_age. In order to edit the query and display a result preview, we need to plug in sample data. So we can define the samples:

```text
p_name: Mike
p_age: 20
```

This results in the following query that is used when editing the query. So in the edit dialog, the following query is used (note that the system automatically handles quotation of strings and dates):

```sql
select * from PERSON where NAME='Mike' and AGE>20
```

Once the editor is closed, the samples are replaced with the template variables again. Note that this replacement is string based, so you should choose parameter names that do not "collide" with other parts of the query. Hence, we choose the prefix p_.

### Graph Queries

Apart from managing traditional queries, the Dashjoin query catalog can also be used to store graph queries.
Dashjoin graph queries use a subset of [GQL](https://www.iso.org/standard/76120.html), the ISO standard
graph query language (whose pattern syntax is also part of SQL as SQL/PGQ). Like queries on document and relational databases,
graph queries return a table where the columns represent the projection variables and each row contains variable values
that match the query pattern / path.

The difference between the query types is that a graph query may return very different record types for a column / variable.
Consider a graph query that returns all related records that are reachable with two hops from the starting record.
Obviously, you will end up on very different records. In the northwind case, starting from an employee, these might be
orders processed by the employee, the employee's boss's boss, and so on. Therefore, Dashjoin graph queries will make
sure that apart from the raw data, the result also contains type information that can be used by the UI in order to
interpret the values.

Graph queries can be run on a specific or on all databases. The records of all tables form the graph:

* a node label is a table: its name (`EMPLOYEES`) or its ID (`` `dj/northwind/EMPLOYEES` ``)
* an edge label is a foreign key column: its name (`REPORTS_TO`) or its ID (`` `dj/northwind/EMPLOYEES/REPORTS_TO` ``).
  An edge points from the record holding the key to the record it references: `->` follows it, `<-` goes backwards, `-` does either

```
MATCH
  p = (start:EMPLOYEES)-[r1:REPORTS_TO]->(boss)-[r2:REPORTS_TO]->(finish)
RETURN
  start._dj_resource, boss.LAST_NAME, finish._dj_resource, p
```

This query traverses the recursive "reports to" relationship. The variables start, boss, and finish
represent the graph nodes. As mentioned before, the engine adds the record metadata. i.e. which database and table / collection
the record comes from. The path variable p matches the entire traversal and contains all nodes and edges (relationships) that were
traversed.

The supported part of GQL:

* one path pattern: `MATCH [p =] [selector] [mode] (node) edge (node) ...`
* nodes: `(variable:LABEL|LABEL2 {COLUMN: value} WHERE condition)`, all parts optional
* edges: `-[variable:REL|REL2]->`, `<-[...]-`, `-[...]-` and the short forms `->`, `<-`, `-` (also `-->`, `<--`, `--`)
* the number of hops after an edge: `{2}`, `{1,5}`, `{1,}`, `{,3}`, `*` (0 or more), `+` (1 or more). Intermediate records can come from any table
* selectors: `ALL` (default), `ANY`, `ANY k`, `ANY SHORTEST`, `ALL SHORTEST`, `SHORTEST k` (per start and end record)
* path modes: `WALK` (default), `TRAIL` (no edge twice), `ACYCLIC` (no record twice), `SIMPLE` (no record twice, except that the path may end where it started).
  An unbounded number of hops needs a selector or a path mode other than `WALK`
* `WHERE` with `=`, `<>`, `<`, `<=`, `>`, `>=`, `IN [...]`, `IS [NOT] NULL`, `AND`, `OR`, `NOT`
* `RETURN [DISTINCT] variable, variable.COLUMN AS name, PATH_LENGTH(p) ... [LIMIT n]`
* parameters: `$name` (and `${name}` like in other queries)
* reserved words (`MATCH`, `PATH`, `ANY`, ...) can be variables or labels only in backticks

Edges are returned as `{_dj_edge: foreign key column ID (dj/db/table/column), _dj_outbound: true if the edge was followed as declared}`.
A quantified edge variable holds the list of its edges.

#### Finding connections

To find out how two records are connected, search for the shortest paths between them and list the relationships that count:

```
MATCH p = ALL SHORTEST (a:CUSTOMERS {CUSTOMER_ID: $customer})-[:CUSTOMER_ID|EMPLOYEE_ID|REPORTS_TO]-{1,6}(b:EMPLOYEES {EMPLOYEE_ID: $employee})
RETURN p
```

When both ends are given by their columns like here, the search runs from both sides until they meet, which keeps it fast even across
several hops. Listing the relationships is important: lookup tables (a country, a status) or generic links (rdf:type) connect almost
every record without telling anything. A search stops with an error if a record has more than 1000 links via one relationship
(leave that relationship out), or if a query reaches more than 100,000 records or runs longer than a minute.

[AQL](https://www.arangodb.com/docs/stable/aql/graphs-traversals.html) and [SPARQL Property Paths](https://www.w3.org/TR/sparql11-property-paths/)
are alternative graph query languages that can be pushed down to the native database query engine if the query is run on the respective ArangoDB / RDF4J
database. The Dashjoin drivers make sure that the query result has the same structure as a corresponding GQL query.

Note that the graphical query editor does not yet support composing graph queries.

## Pages Dashboard

While Dashjoin has a rich default page layout that is suitable for many use cases, every aspect of the display can be configured using the functionality described in this section.

The pages dashboard provides you with an overview of the available pages in the system. The first table shows the dashboards available in the system. This is a mix of system pages, which are explained in more detail in the next section, and pages created by the user via the "Create a New Page" form.

The page contains a link to custom widgets. This allows you to customize the app frame around the page content:

* dj-toolbar: the toolbar at the top (logo, navigation icons, search, language and dark mode switches, user name, and logout)
* dj-sidenav: the side navigation
* dj-header: an optional header above the page content, showing breadcrumbs and the page heading
* dj-frame: the app's defaults for which of these regions are shown

You can edit those by visiting the page /resource/config/widget/dj-toolbar, /resource/config/widget/dj-sidenav, etc.
A typical use case would be to edit the roles that are required for an icon to appear.
You can also add an icon pointing to your custom dashboard page.
Since the dj-toolbar is shipped with the system, you can revert back to the original version by clicking delete on this page.
Each page, table layout, and record layout can override the frame defaults via its `frame` setting
(see the [widget reference](widget-reference.md)).

Finally, the layouts table provides an overview of all tables and whether the default layout is used or whether the user has customized the layout using the layout editor.

Pages are located under /page/Pagename. Like all other UIs, they show the toolbar, the side navigation, and the main page content.
A page can hide the toolbar, the side navigation, or both via the `frame` setting on its layout, so that only the main page content is rendered.
This feature can be used for providing simplified UIs or simple landing pages. The classic URL /full/Pagename still works and shows the page without toolbar and side navigation.

### System Pages and Layouts

The system comes with a set of system pages (e.g. Home and Info) and some layouts for databases, tables, queries, etc. These layouts contain much of the functionality described in this reference guide.

System pages can be changed using the editor introduced below, however, a delete operation does not delete them altogether, but rather resets them to the "factory" state. This ensures that you cannot accidentally damage a system permanently using the editor.

### Layout Editor

Administrators activate the layout editor by pressing the pen symbol in the toolbar, or by pressing Alt + Shift + E (Option + Shift + E on a Mac).
The shortcut also works on pages that hide the toolbar.
You will remain on the page, which is now shown in edit mode, and a panel opens on the right. The panel offers:

* Undo / redo: undo an unwanted change
* Save: saves the changes
* Use default: deletes the page's own table or record layout and uses the default layout again
* Cancel: leaves the editor without saving. If you navigate away with unsaved changes, the editor asks whether to discard them

On the page, you edit widgets directly:

* Select: click a widget to edit its properties in the panel. An arrow selects the surrounding widget, and "Page settings" selects the page itself
* Move: drag a widget by its handle, or use the arrows to move it before the previous or after the next widget
* Resize: drag the right edge of a widget to set its width on the 12 column grid
* Duplicate and delete: buttons on the selected widget

The panel has three tabs:

* Widget: the properties of the selected widget, such as texts, expressions, queries, icons, and roles. For tables and forms, the columns and form fields are edited as a list: move, remove, add, and open a dialog with the settings of a column or field
* Add: the widgets you can add. Click a widget to add it after the selected widget (or into a selected container), or drag it onto the page
* JSON: the layout of the selected widget as JSON. This is useful for settings the forms do not offer (marked as "Dashjoin Studio only" in the widget reference)

The page settings define the frame of the page: which toolbar, sidebar, and header to show, whether the sidebar is open, and the page and browser tab titles.

When you edit the layout of a table or record page that uses the default layout, saving stores a copy of the layout for this table.

### Expression Editor

Expressions are used in various places throughout the platform. The next sections describe the different usage scenarios in more detail. Whenever an expression is to be edited on a form, Dashjoin allows you to do this via the expression editor component which is explained in this section.

The expression field is a text field. The expand button in its corner opens a large editor that also shows a result preview:
press "Preview" or Ctrl + Enter to evaluate the expression with the context of the page you are on (the record, the user, session variables).
The preview does not change anything: functions that modify data or have other side effects are not run.

As an example, you can navigate to the info page, enter the page edit mode and edit the user display widget. The widget displays the result of the following expression which projects the user field from the page context (the composition of the context is explained in the next section):

```text
{"user": user}
```

If you delete the closing curly bracket and run the preview, the system will tell you that the expression is invalid and where the problem is. Now enter the following expression that calls the built-in read:

```text
$read()
```

The system will tell you about missing parameters. Now change the expression to:

```text
$read("northwind", "EMPLOYEES", 2)
```

Assuming you have the demo application installed, this will show the JSON of the respective record in the employees table of the northwind database. Finally, setting the expression to

```text
$
```

displays the entire page context.

## Function Page

The function page (the wrench icon in the toolbar) works a lot like the database page. It shows a table of the functions that have been created on the system, along with their runtime. To create a new function, you first need to select the function type. Depending on your choice, you can enter the respective configuration parameters. The function type specifies whether the function is read only or whether it has side effects like sending email or writing data. Finally, the roles specify which user role is allowed to run the function. Functions define extract load transform operations that load data into one of the databases, email endpoints, or access the RESTful web services.

Apart from creating and editing functions, you can also run the functions from the function page: select functions in the table and use the Run action,
or press the button on the page of a function, which also shows the start, end, and status of the last run.
The page of an AI app function shows a chat instead.
Note that functions will be called without any parameters.
If you would like to run functions with parameters, use the JSONata Notebook.
Please refer to the [Functions](developer-reference.md) chapter for a detailed listing of all supported functions.

## General Information Page

This page contains some basic information about the platform version and installation parameters.
At the top of the page, you find some important links that are grouped into the following four categories:

### User Information

This section shows the user name, email, and roles. In addition, you can find links to the roles and tenant users
tables. These are used for configuring roles and access control. For details, please consult the section
security and access control.

### App

The app section contains links to the following pages:

* App API: This page allows you to use Dashjoin to implement an existing OpenAPI spec, publish schemas and paths to your OpenAPI spec, and generate an OpenAPI spec for your Dashjoin app
* Lint: This page runs a large number of tests on the current Dashjoin app and provides information about potential errors such as invalid JSONata expressions, malformed widget definitions, etc.
* Function Library: This page lists all defined functions along with the test cases. You can also run the test cases from there. See the JSONata library section on the [concept](concepts.md) page for more information.
* Notebook: this is an area that works much like a jupyter notebook. You can conveniently experiment with JSONata there
* Git: this page provides a lightweight way to manage version control of your app. For more information please refer to the section development / production

### Configuration

This section provides links to the system configuration. You can define certain user interface customizations there,
configure database search parameters, and define some other system settings.

The configuration database is a built-in database that defines queries, function, registered databases, etc. 
Every role defined in the system must have read-only
access to the configuration database. On this page, you can define which roles have access to which system tables and you can
upload system tables (e.g. for importing users).

### Databases

The databases section shows a link to the query performance table. This table helps you to identify
performance problems in your app. The ER diagram is a convenient way of visualizing your database schemata.
Data Catalog is a central place to either enter or have AI suggest table and column descriptions.
The Business Logic Catalog provides the same functionality for documenting queries and functions.
These descriptions are key whenever you would like AI to generate queries, create sample data,
or use business logic via MCP tools. Note that in order to have AI suggest descriptions, you
need to have AI assistant configured along with a dj-copilot AI App.
