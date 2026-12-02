# Widget Reference

The following sections describe the platform widgets and which configuration options are available for them.
You can create custom widgets and use them just like platform widgets.
Please refer to the section [Developing a Custom Widget](development-production.md#developing-a-custom-widget).

A layout is a tree of widgets. Pages are stored in config/page, table and record layouts in config/Table
(tableLayout and instanceLayout), and reusable widgets in config/widget:

```json
{
  "widget": "page",
  "children": [
    { "widget": "chart", "title": "Customers per country", "database": "northwind", "query": "group", "chart": "bar", "class": "md:col-span-8" },
    { "widget": "markdown", "class": "md:col-span-4", "markdown": "Hello **${user}**" }
  ]
}
```

All widgets support the following options:

* title: heading shown above the widget; may contain `${...}` templates
* class: [Tailwind](https://tailwindcss.com/docs) classes on the widget's frame. The children of a page are placed on a 12 column grid. A widget spans all 12 columns unless its class says otherwise: `md:col-span-8` and `md:col-span-4` share a row from medium screens up, while on phones, every widget is full width. Other classes work the same way, e.g. `hidden md:block` hides a widget on small screens, `h-full` makes widgets in a row equally high
* card: draw the widget on a card (true) or not (false). Without this setting, the widget type decides: table, edit, create, links, variable, notebook, and a button with a form have a card, all other widgets do not
* style: inline CSS for the widget's frame (in camelCase, e.g. marginTop). Use it only if no class covers what you need, and do not set colors or fonts here, since they would ignore the app's theme and dark mode
* roles: show the widget only if the user is in one of these roles
* if: show the widget only if the JSONata expression is true
* cached: reuse the results of the widget's expressions and queries for 5 minutes instead of fetching them every time the widget is shown

The layout editor offers the title and sets the width when you drag the right edge of a widget.
The other options can be edited using Dashjoin Studio or the JSON tab of the layout editor.
Options marked "Dashjoin Studio only" below are handled the same way.

Layouts created with earlier versions use the options size (the width on the 12 column grid) and fxHide (hide on small screens).
These are still read (as `md:col-span-N` and `hidden md:block`), but new layouts should use class instead.

Widgets can be grouped into the categories below.
See [appendix widgets](appendix-widgets.md) for examples.
The [Dashjoin demo application](https://github.com/dashjoin/dashjoin-demo) shows each feature with all its options
(see the "ref-..." pages in the model/page folder).

## Container Widgets

Container widgets can contain other widgets. All container widgets have features that control under which
conditions content is shown or hidden. Please note that these features are enforced on the client and thus
can be manipulated by malicious users. Specifically, do not rely on these features to implement security
and data privacy. You can safely restrict access on the server side by applying access control to
functions, databases, tables, and queries.

To group several widgets on one card, use a container with `"card": true`. Widgets inside it do not get a second card.

### container

Container with a plain layout

* redrawInterval: redraw interval (seconds). Periodically reads the data of the contained widgets again (e.g. the progress of a running function)
* foreach: expression that evaluates to an array of objects. The children of the container are rendered for each object, with the "value" context set to the respective array item (Dashjoin Studio only)
* itemsClass: Tailwind classes for the list of foreach items (default: a column), e.g. "flex-row flex-wrap" for items side by side (Dashjoin Studio only)

### expansion

Collapsible container with nested widgets

* text: header of the panel
* expression: optional expression to compute the widget's initial expansion state

### page

The page widget is present at the root of any page, table layout, and record layout.

* onRender: expression that is evaluated when the page renders in the browser, before its widgets. This is useful if you need to initialize variables that are used in expressions of other widgets, or to redirect to another page
* frame: the app frame around this page (see below)

Everything around the page content is a layout stored in config/widget: the toolbar (dj-toolbar), the side navigation (dj-sidenav),
and optionally a header above the content (e.g. dj-header, showing breadcrumbs and the page heading).
The app's defaults are the frame of the dj-frame widget.
A page, table layout, record layout, or the search page changes them with frame on its root:

```json
{
  "widget": "page",
  "frame": { "sidebar": false, "title": "Order ${pk[0]}", "tabTitle": "${title} · Northwind" },
  "children": [ ... ]
}
```

* toolbar, sidebar, header: the widget to use for the region (defaults: dj-toolbar, dj-sidenav, no header). false hides the region
* sidebarOpen: the side navigation is open when the app starts
* title: the page's title, a `${...}` template (default: page ID, table name, record label, or search term)
* tabTitle: the browser tab's title, a `${...}` template (default: `${title}`)

Expressions in the frame widgets see the context fields view (page, table, record, or search), title, and crumbs.
A page without toolbar, sidebar, and header takes the whole window.
Example: [dashjoin-demo: ref-frame.json](https://github.com/dashjoin/dashjoin-demo/blob/main/model/page/ref-frame.json)

### stepper

The stepper widget shows its children as the steps of a wizard. A child's title labels its step.
The step shown (starting at 0) is a session variable named by the variable option (default: step).
Any widget can move it, for instance a button in the step with the expression
`($setVariable('customer', form.customer); $setVariable('step', variable.step + 1))`.
The stepper keeps the step within its steps and resets it when the page is left. Finished steps can be clicked to go back.
Layouts created with earlier versions use the functions $stepForward(), $stepBack(), and $setActiveStep(i). These still work for the default variable step, but new layouts should use $setVariable.

* variable: name of the session variable holding the step (default: step)

Example: [dashjoin-demo: NewOrder.json](https://github.com/dashjoin/dashjoin-demo/blob/main/model/page/NewOrder.json)

### tabs

The tabs widget displays its children in a container which allows selecting the current tab on top.
The child titles are used as a label, and roles and if hide a tab. Only the active tab is shown.
The active tab is remembered per page for the browser session.

* foreach: expression that evaluates to an array of objects. A tab is shown for each object, displaying the first child with the "value" context set to the respective array item (Dashjoin Studio only)

Example: [dashjoin-demo: Products.json](https://github.com/dashjoin/dashjoin-demo/blob/main/model/page/Products.json)

## Form Widgets

Form widgets (button and variable) can show a form. The form is a JSON schema in the widget's schema option.
Every field uses a unique name which is in turn used as the key in the resulting JSON structure.
See [appendix inputs](appendix-inputs.md) for examples.

```json
{
  "widget": "button",
  "text": "Greet",
  "schema": {
    "type": "object",
    "required": ["name"],
    "properties": {
      "name": { "type": "string", "title": "Your name", "class": "md:col-span-6" },
      "age": { "type": "integer", "class": "md:col-span-6" }
    }
  },
  "onClick": "'Hello ' & form.name"
}
```

A field has a type (string, number, integer, boolean, array, or object - default: string) and can use one of the following widgets:

* select: a select box with the field's options (see below)
* auto complete: a text field that suggests the field's options while typing
* multi select: like select but allows multiple selections, returns an array
* key value: allows entering any key value pairs, returns an object
* password: like string but hides the input
* textarea: like string but uses a multi-line input
* date: like string but uses a date picker
* time: like string but uses a time picker
* datetime: like string but uses a datetime picker
* file: like string but uses the content of an uploaded file as the value
* binary file: like file, but uses a data URL (base64 encoding)
* file with metadata: like file but includes file metadata ({name, lastModified, size, type, value})
* binary file with metadata: like binary file but includes file metadata
* voice: like string, but offers a speech to text input option
* qrcode: like string, but offers a QR code scanner
* json: any JSON value as text

Without a widget, a boolean field displays an on/off toggle and a number field displays a number input.

Further field options include:

* title: an optional title for the input element
* description: a help text for the field
* class: Tailwind classes to place the field on the form's 12 column grid (e.g. md:col-span-6)
* readOnly: the input is inactive
* required: list the field in the form's required array
* format: an optional format validation (e.g. email or uri)
* pattern, minLength, maxLength, minimum, maximum, errorMessage: validation rules (Dashjoin Studio only)

The values a field offers are defined as follows:

* options: JSONata expression yielding the options. These can be plain values or objects with label and value, for instance a literal list `[{'label': 'Active', 'value': 'A'}]` or a computed list `$all('config', 'dj-role').ID`
* widget select: the options are a closed list. Otherwise, the options are suggestions while typing
* examples: suggestions while typing; the first one is also the placeholder
* ref: the field holds the key of a record, e.g. dj/northwind/CUSTOMERS/CUSTOMER_ID. The field shows the records' labels and searches the table while typing

Structured values get controls according to the schema:

* type object with properties: a group of fields
* type object with additionalProperties (or widget key value): key / value rows
* type array with string or number items: chips; with options, a list to pick from. With widget select on the array, only the options can be chosen (e.g. roles)
* type array with object items: a list of items that can be opened, added, removed, and moved
* anything else: JSON text

This example displays a form to enter an object with a field emails which is an array of strings:

```json
{
  "widget": "button",
  "onClick": "form",
  "schema": {
    "type": "object",
    "properties": {
      "emails": {
        "type": "array",
        "items": {
          "type": "string"
        }
      }
    }
  }
}
```

If you choose one of the file upload widgets, you can add the attribute multiple: true via Dashjoin
Studio. This allows you to upload multiple files at once. Note that the return value changes from
a single value to an array if you do so.

In addition to the attribute multiple, you can specify capture: user or capture: environment.
This setting allows taking and uploading a photo using the inward or outward camera.
The field accept can be set to the accepted file types (e.g. image/* or .csv), and
the field limit can be used to restrict the maximum file size in MB.

Fields that depend on the value of another field are defined with the oneOf keyword: each branch names its value of a discriminator field with const,
and the form shows the fields of the branch matching the selected value (see the [FAQ](faq.md)).

Example: [dashjoin-demo: ref-forms.json](https://github.com/dashjoin/dashjoin-demo/blob/main/model/page/ref-forms.json)

Layouts created with earlier versions define form fields with the options choices, choicesUrl, jsonata, displayWith, or as separate input widgets.
These are still read, but new layouts should use the options above.

### button

Runs / evaluates an expression when clicked.

* text: text shown for the run button (default is "Run")
* onClick: evaluates this expression when clicked. If the button has a form, the form is checked first and its values are available as form.field. The result, if any, is shown
* schema: the form shown before the expression runs (see above)
* expression: optional expression - the form fields are initialized with the result of this expression
* schemaExpression: optional JSONata expression that computes the JSON Schema of the form, instead of schema (Dashjoin Studio only)
* deleteConfirmation: optional confirmation question asked before running (Dashjoin Studio only)
* icon: icon to show left of the text. An icon without text is an icon button, named by tooltip (Dashjoin Studio only)
* tooltip: the name of an icon button (Dashjoin Studio only)
* onScan: allows filling out the form using a QR code - onScan contains an expression that is called when the data is scanned. The expression can compute a value similar to the "expression" above. The QR code is passed in the context field "scanned" (Dashjoin Studio only)

You can also prompt the user via JSONata:

```
$confirm('Are you sure?') ? perform action : 'cancelled'
```

Layouts created with earlier versions use print instead of onClick. This is still read.

Example: [dashjoin-demo: ref-dialogs.json](https://github.com/dashjoin/dashjoin-demo/blob/main/model/page/ref-dialogs.json)

### create

Creates new database records:

* text: text shown for the create button (default is "Create")
* columns: the fields shown, in this order (default: all, in the table's order)
* schema: hints per field over the table's metadata (title, widget, options, ...). "hidden": true or "exclude": true leaves a field out

### edit

Allows editing a database record. The form is built from the table's metadata. Its fields can be customized in the layout editor.

* text: text shown for the save button (default is "Save")
* columns: the fields shown, in this order (default: all, in the table's order)
* schema: hints per field over the table's metadata (title, widget, options, ...). "hidden": true or "exclude": true leaves a field out
* noDelete: do not show the delete button
* deleteConfirmation: question asked before deleting (default: "Delete this record?", Dashjoin Studio only)
* editRedirect: redirect after save (Dashjoin Studio only) - record: stay on record page (default), table: back to table view, or a URL
* deleteRedirect: redirect after delete (Dashjoin Studio only) - table: back to table view (default), or a URL

Only the changed fields are saved.

### variable

Displays a form that allows setting session variables. If a variable "x" is defined and set, it can be referenced in other widgets using "variable.x".
Every widget whose expression or query arguments use a variable is updated when the variable changes.
A variable can be set via a URL query parameter. Appending ?a=1&b=test to the URL will set variable.a to "1" and variable.b to "test". Note that only string variables can be set this way, so you might have to use $number(variable.a) when using the variable.

* text: text shown for the apply button (default is "Apply")
* schema: the form fields; each one sets the session variable of the same name

Example: [dashjoin-demo: ref-variables.json](https://github.com/dashjoin/dashjoin-demo/blob/main/model/page/ref-variables.json)

## Regular Widgets

### aichat

Chat widget for interacting with large language models.
Answers are shown as markdown along with the sources and tools that were used to compute them.

* expression: an expression to compute the initial state of the widget. This is an object with the following fields:

```
{
  "messages": [{role, content}],                    // the chat messages
  "uploadEnabled": boolean                          // like the widget setting, allows the setting to be dynamic
  "placeholder": string                             // shows an input placeholder for the initial user input (e.g. like How may I help?)
}
```

The content is usually a string, but may also contain images and documents (see the OpenAI documentation).

* onChat: an expression that is called when the user sends a request. The expression is called with the context: messages, newMessage, files, and query.
Messages represent the current conversation state of the widget. NewMessage is the message sent by the user.
The expression returns the AI's answer: a text, a message, the new message list, or the AI app's response. Usually you can use "$sse('aia', $append(messages, newMessage))" or "$call('aia', $append(messages, newMessage)).choices.message.content", where "aia" is the name of the AIApp function to call. The function sse streams the answer (the user can stop it), call works synchronously.

* placeholder: shows an input placeholder for the initial user input (e.g. like How may I help?)
* uploadEnabled: allow the user to attach files (images as they are, other files as their text)
* extensions: supported upload file extensions, e.g. ["pdf", "docx"]
* limit: maximum file size (MB)
* voice: true if voice input and output is activated (Dashjoin Studio only)
* language: language to use for voice (defaults to the user's language, Dashjoin Studio only)
* display: replacements in answers before they are shown: regular expression -> replacement (Dashjoin Studio only)
* baseUrl: prefix for relative links in answers (Dashjoin Studio only)
* linkIsId: relative links in answers are record IDs which are URL-encoded before baseUrl is prepended (Dashjoin Studio only)

The following example shows a minimal configuration with the parrot AI showing an initial message.

```
{
    "onChat": "newMessage.content",
    "expression": "{'messages': [{'role': 'assistant', 'content': 'I am a parrot'}]}",
    "widget": "aichat"
}
```

This is a normal configuration using an AIApp:

```
{
    "onChat": "$sse('aia', $append(messages, newMessage))",
    "uploadEnabled": true,
    "widget": "aichat",
    "voice": true
}
```

### analytics

Like chart and table, but allows exposing query filters to the user. The query can be based on a table or a base query. The widget configuration allows defining projection, aggregation, and filters in the widget configuration (i.e. without having to rely on the query catalog).

* database: database to run the query on (default: the current one)
* table: the table to query and filter (default: the table of the table page)
* chart: how the result is shown: table (default), a chart type (bar, line, pie, doughnut, radar, polarArea), or none to show only the filters
* columns: a list of columns to project / aggregate from the table or query, e.g. `{"name": "COUNTRY", "aggregation": "GROUP_BY"}`. Aggregations are GROUP_BY, COUNT, COUNT_DISTINCT, SUM, AVG, MIN, MAX, GROUP_CONCAT, and STDDEV
* filter: a list of filters to expose to the user, e.g. `{"name": "COUNTRY", "operator": "IN", "input": "selectmultiple"}`. Operators are =, <>, LIKE, IS_NULL, <=, >=, BETWEEN, and IN. Inputs are text, slider, switch, date, select, and selectmultiple. Empty inputs do not filter
* onChange: expression that is called with the result rows whenever they change (e.g. to set a variable for other widgets)
* perPage: rows per page of the result table
* hideTablePagination: if true, hide table pagination
* hideTableActions: if true, hide export and filter buttons on the table

The following settings are available in Dashjoin Studio only:

* query: optionally base the widget on this query instead of a single table
* arguments: optional expression resulting in query arguments

Example: [dashjoin-demo: Sales.json](https://github.com/dashjoin/dashjoin-demo/blob/main/model/page/Sales.json)

### chart

Chart for visualizing query results.

* database: database to run the query on
* query: query to run; the query is expected to project the following column structure:
    * label followed by a value column: in this case, a chart with a single series is shown. The first column is used as the series axis label and the second column is used as the value range
    * two label columns followed by a value column: in this case, a chart with a multiple series is shown. The first column identifies which series the row belongs to. From there, the process described above is repeated
* arguments: optional expression resulting in query arguments
* chart: chart type: bar (default), line, pie, doughnut, radar, or polarArea
* graph: specifies whether the query is a graph query
* expression: allows configuring the widget via JSONata. If omitted, the widget uses $query(database, query, arguments)
* chartOptions: a [Chart.js options object](https://www.chartjs.org/docs/latest/configuration/) that is merged over the defaults - for instance, `{"scales": {"y": {"min": 0}}}` makes sure the y-axis starts at 0 (Dashjoin Studio only)

Layouts created with earlier versions set the chart options as key value pairs in style (e.g. scales.y.min = 0). These are still read and translated to chartOptions.

Examples: [dashjoin-demo: Home.json](https://github.com/dashjoin/dashjoin-demo/blob/main/model/page/Home.json),
[dashjoin-demo: Sales.json](https://github.com/dashjoin/dashjoin-demo/blob/main/model/page/Sales.json)

### diagram

Allows displaying and editing data as a graph of nodes and edges. Every edit runs an expression of the layout, so the diagram can stand for any data.

Nodes are represented by the following JSON structure (a node with database and table opens its record on double click):

```
{
  id: node id
  database: database name
  table: table name
  position?: {
    x: coordinate
    y: coordinate
  },
  data?: {
    label: display label
  }
}
```

Edges are represented by the following JSON structure:

```
{
  source: id of the edge source node
  target: id of the edge target node
  id?: edge id
  label?: edge label
}
```

Without positions, the diagram is laid out top to bottom.

* nodes: JSONata that generates a list of nodes
* edges: JSONata that generates a list of edges
* moveNode: optional JSONata to persist new coordinates when a node is dropped (e.g. $update("northwind", "EMPLOYEES", node.id, {"Y": node.position.y})). Without it, the record's X / Y columns are saved, if its table has them
* addNode: optional JSONata to persist a new node that was added via Shift / Cmd click on the background. The expression gets node: {label, position} and returns the new node (e.g. ($x := {"id": node.label, "x": node.position.x, "y": node.position.y}; $create("db", "table", $x); $x) )
* removeNode: optional JSONata to remove a node in the DB (passed via node.id). Without it, nodes cannot be deleted
* addEdge: optional JSONata to create a relationship when dragging from one node to another (passed via edge.source, edge.target). Without it, nodes cannot be connected
* removeEdge: optional JSONata to remove a relationship (passed via edge.source, edge.target). Without it, edges cannot be deleted

Note that node and edge ids are text. Use $number(edge.source) when comparing with a numeric column.

Example: [dashjoin-demo: Team.json](https://github.com/dashjoin/dashjoin-demo/blob/main/model/page/Team.json)

### display

Displays the result of an expression:

* display: expression to display
* schema: how the value is shown (see below)
* hideTablePagination: if true, hide table pagination
* hideTableActions: if true, hide export and filter buttons on the table

Depending on the result of the evaluation, one of the following cases applies:

* a single result value is displayed as is
* an object is displayed as a key-value list
* if the object has exactly the keys "database", "table", and "pk" (an array with the values of the key columns), the result is displayed as a link to the record identified by these values, using the record's label
* if the object has exactly the keys "database", "table", "pk", and "page", the result is displayed as a link to the record identified by these values and uses the specified page to visualize the record
* an array of objects is displayed as a table
* if the object has exactly the key "img" (with optional width and height), the result is displayed as an HTML image with the value of the img field being used as the image src attribute
* if the object has exactly the key "href" or the keys "href" and "label", the object is displayed as a hyperlink (links to another page in the app are app paths, for instance, the href "/page/Info" links to the Info page)
* if the object has exactly the key "qrcode", the string is displayed as a QR code

The schema option describes how the keys of an object (or the columns of a table, via items.properties) are shown. The data itself is not changed:

* title: the label of the key / column header
* icon: a [Material icon](https://fonts.google.com/icons) shown before the key
* format: uri (a link), email, date, date-time, time, currency:EUR (currency:EUR:0 without cents), percent, number, number:2
* contentMediaType: image/... shows a picture (URL or data URL)
* options: shows codes by their name, using a literal [{label, value}] list

Example:

```json
{
  "widget": "display",
  "display": "{'item one': 'this item''s value', 'item two': 'another value', 'total': 1234.5}",
  "schema": {
    "properties": {
      "item one": { "icon": "traffic" },
      "item two": { "icon": "turn_left" },
      "total": { "format": "currency:EUR" }
    }
  }
}
```

Layouts created with earlier versions map keys to icons with the option icons. This is still read and translated to the schema.

Example: [dashjoin-demo: ref-styling.json](https://github.com/dashjoin/dashjoin-demo/blob/main/model/page/ref-styling.json)

### editRelated

Allows editing the records of another table that point to the current record, e.g. the order lines on an order.
The table shows the related rows. Selected rows can be deleted or edited in a dialog, and the form below adds a record with the foreign key set.

* prop: ID of the foreign key column on the related table, e.g. dj/northwind/ORDER_DETAILS/ORDER_ID
* columns: columns to display in the table and the forms
* schema: hints per column / field over the table's metadata (title, widget, options, ...)
* text: label of the create button

### graph

Displays records as nodes and foreign keys as links.
A click on a node adds its neighbours (its foreign keys and the records pointing to it), a right click removes it, and a Ctrl / Cmd click shows its details.
The toolbar allows adding records by search, undoing the last change, toggling labels, and adding the neighbours of all nodes of a table or hiding it.

* nodes: expression to generate the first nodes: records ({database, table, pk}), rows with _dj_resource, or the paths of a GQL graph query
* _3d: if true, displays the graph in 3D, 2D otherwise
* labelFilter: labels containing this text are not shown (Dashjoin Studio only)
* relationships: the relationships preselected in "Find connection" (foreign key column IDs or names; default: all)
* maxHops: the default number of hops in "Find connection" (default: 4, Dashjoin Studio only)

To add a single starting node, you can simply use the following expression for "nodes":

```text
{
  "database": "northwind",
  "table": "EMPLOYEES",
  "pk": [1]
}
```

To add all employees, you can select all employee IDs and convert them into resource objects as shown above:

```text
$all("northwind", "EMPLOYEES").EMPLOYEE_ID.{
  "database": "northwind",
  "table": "EMPLOYEES",
  "pk": [$]
}
```

Alternatively, you can use a GQL graph query:

```text
$adHocQueryGraph("*", "MATCH (e:EMPLOYEES) return e").e
```

The previous examples only added nodes to the canvas. You can use GQL to pre-select a path:

```text
$adHocQueryGraph("*", "MATCH p = (e:EMPLOYEES)-[:REPORTS_TO]->(x) RETURN p").p
```

To show how two records are connected, search for the shortest paths between them:

```text
$adHocQueryGraph("*", "MATCH p = ALL SHORTEST (a:CUSTOMERS {CUSTOMER_ID: 'ALFKI'})-[:CUSTOMER_ID|EMPLOYEE_ID]-{1,4}(b:EMPLOYEES {EMPLOYEE_ID: 1}) RETURN p").p
```

The details of a node also offer "Find connection": pick the other record with a click in the graph, choose the relationships that count and the maximum number of hops,
and the shortest paths are added and highlighted.
Leave out lookup relationships like a country or a status, since they connect almost everything.

Example: [dashjoin-demo: Team.json](https://github.com/dashjoin/dashjoin-demo/blob/main/model/page/Team.json)

### html

Displays custom HTML

* html: HTML to display
* context: an expression that allows setting additional context variables that can be referenced via `${context.VARIABLE}`
* script: JavaScript that is run after the HTML is inserted

Values inserted via `${...}` are escaped, so data never adds markup or scripts to the page.
Hyperlinks to other pages in the app use app paths like /page/Info.
If you need custom behavior, consider writing a [React widget](development-production.md#developing-a-custom-widget) instead.

Example: [dashjoin-demo: Layout.json](https://github.com/dashjoin/dashjoin-demo/blob/main/model/page/Layout.json)

### icon

Displays a hyperlink icon with tooltip

* href: optional link target
* icon: [Material icon](https://fonts.google.com/icons) name, e.g. "home"
* tooltip: icon tooltip

### links

Displays links to related records

### map

Displays a map ([OpenStreetMap](https://www.openstreetmap.org)) for a given location.

* display: expression that results in a location: an address, [lat, lon], a list of addresses, or an object as explained below. A two-letter ISO country code is located from a built-in table. Other addresses are looked up with the [OpenStreetMap Nominatim](https://nominatim.org/release-docs/latest/api/Search/) service from the browser
* database, query, arguments: instead of display, a catalog query whose rows are the points. The rows have lat / lon (or latitude / lng / longitude) or address columns, plus optional color, radius, tooltip, popup, and href columns
* onClick: expression that is run on a click with the clicked point, line, or area as value (a click on the map itself: {lat, lon}), e.g. $setVariable('country', value.Country). Without it, a point's href is opened

The map can be fed with the following data:

```text
{
  center: {lat, lon}   // map center
  zoom: number         // zoom level where globe=1 and street=15
  fit: [[south, west], [north, east]]  // the area to show
  points: [            // array of marker points
    {
      address: string  // address where marker is placed or marker coordinates
      location: {lat, lon}
      color: string    // marker color
      radius: number   // marker radius
      tooltip: any     // additional info to be displayed in tooltip or popup
      popup: any       // any JSON is displayed like in the display widget
      href: string     // link opened on click
    }
  ]
  lines: [{path: [[lat, lon], ...], color, weight}]
  areas: [{path} or {center, radius}]   // polygons or circles (radius in meters) with color, tooltip, popup, href
  geojson: Feature, FeatureCollection, or geometry
  countries: {"DE": 1200} or [{country, value, color, tooltip, popup, href}]   // countries colored by value
  heat: [[lat, lon, weight], ...]       // a heat map
  cluster: true                         // group close points
  legend: [{color, text}]
  scale: true                           // show a scale
  locate: true                          // a button that shows the user's position
  tiles: URL with {z}/{x}/{y} or {url, attribution, maxZoom}   // another map style
}
```

Note that most information is optional. The platform chooses good defaults. Without fit, center, and zoom, the map shows everything.
For instance, you can display a single address with a link to a record page as follows:

```json
{
  "points": [
    {
      "address": "London",
      "popup": {
        "database": "northwind",
        "table": "CUSTOMERS",
        "pk": [ "AROUT" ]
      }
    }
  ]
}
```

If you would just like to show a marker at London, you can simply pass the string:

```json
"London"
```

Note that addresses are sent to the Nominatim service and are looked up at a rate of one per second.
Prefer coordinates or country codes if you show many points.
The map is 400 pixels high unless the class option sets a height (e.g. h-[300px]).

Example: [dashjoin-demo: ref-maps.json](https://github.com/dashjoin/dashjoin-demo/blob/main/model/page/ref-maps.json)

### markdown

Displays markdown

* markdown: markdown to display; may contain `${...}` templates
* context: an expression that allows setting additional context variables that can be referenced via `${context.VARIABLE}`
* baseUrl: prefix for relative links in the markdown (Dashjoin Studio only)
* linkIsId: relative links are record IDs which are URL-encoded before baseUrl is prepended (Dashjoin Studio only)

Values inserted via `${...}` are escaped, so data never adds markup to the page.
The HTML generated by the markdown engine is sanitized in order to avoid XSS vulnerabilities:
tags, links, images, tables, and class and style attributes are kept, while scripts, event handlers, and javascript: links are removed.

Hyperlinks to other pages in the app use app paths like /page/Info.
Images and other files in the app's assets folder are referenced with absolute URLs, e.g. `![logo](/assets/images/logo.svg)`.

### mdxeditor

This component offers a full fledged WYSIWYG markdown editor that can be extended with custom actions to call
any JSONata expressions.

* markdown: markdown to display; may contain `${...}` templates
* context: an expression that allows setting additional context variables that can be referenced via `${context.VARIABLE}`
* actions: like a table's actions: a label mapped to a JSONata expression (a button), or a label mapped to a set of labels and expressions (a menu)

The action expressions see the context fields markdown (the edited text), selection (the selected text, "" if none), and menuItem.
They return {"markdown": ...} to replace the text or {"selection": ...} to replace the selection.
Any other result leaves the text as it is.

Consider the following example. The markdown and context work just like the markdown widget above. This widget
allows the user to edit the text and call expressions via buttons and a menu.

```json
{
  "widget": "mdxeditor",
  "markdown": "# Hello ${user} ${context}",
  "context": "'my context expression'",
  "actions": {
    "longer operation": "($progress({'message': 'working'});$sleep(1000))",
    "Label": {
      "alert popup": "$alert('selection: ' & selection & '. markdown: ' & markdown)",
      "replace": "selection ? {'selection': 'replace'} : {'markdown': 'replace'}"
    }
  }
}
```

The first action displays a button in the menu bar that shows a progress message.
The second item displays the menu "Label" that has two items:

* alert popup: shows that we can use the context fields markdown and selection to access the entire document (with the user's changes) or the text selected in the editor
* replace: if a text is selected, replaces the text with "replace", otherwise, replaces the entire text with "replace"

Layouts created with earlier versions define the menus with the options expression and properties. These are still read.

Example: [dashjoin-demo: Newsletter.json](https://github.com/dashjoin/dashjoin-demo/blob/main/model/page/Newsletter.json)

### notebook

This widget is the JSONata equivalent of a Jupyter notebook. It allows composing and running several expressions.
The result of every expression is stored in the browser session. You can also assign variables and use them
in other expressions. The widget is only shown to users with the admin role.

The widget offers a save function at the bottom. This saves the entire page and the expressions contained within.
Please note that the notebook widget should only be used as the sole widget on the page, since saving the notebook
will delete other widgets you might place on the page.

### table

Displays query results as a table

* database: database to run the query on
* table: database table whose records are shown (paged and sorted by the database)
* query: query to run
* arguments: optional expression resulting in query arguments
* graph: specifies whether the query is a graph query
* expression: allows configuring the widget data via JSONata which must evaluate to an array of objects. Note that the table is able to display links, images, and lists thereof. Please refer to the display widget for information on how the JSON data must be structured. If omitted, the widget uses $query(database, query, arguments)
* columns: the columns to show, in this order (default: all). Other columns are not shown, not even in the column chooser
* schema: how values are shown (see the display widget) and hints per column. In the schema, "hidden": true starts the table without the column (the user can choose it), "exclude": true never shows it, and "filter" is the filter the column starts with (e.g. "Germany" or "> 100")
* actions: actions on the selected rows: a button label mapped to a JSONata expression which gets the rows as selected, e.g. `{"Run": "selected.$call(ID)"}`
* deleteConfirmation: optional confirmation message before bulk deleting records
* perPage: default number of rows to display
* mode: defines how the table is displayed. 'desktop' shows the normal wide table with all columns (this is the default). 'mobile' shows a narrow list view with up to three column values and an icon. 'auto' uses the list on small screens
* hideTablePagination: if true, shows all rows on one page
* hideTableActions: if true, hides the filter, column chooser, and export buttons on the table
* editable: if true, the cells can be edited in place (see below)

Database and table can be omitted on table pages. In this case, the widget displays the records of the respective table.
On database tables, the user can select rows and delete them. On query or expression results, rows can only be changed via actions.
The page, page size, sort order, filters, and hidden columns are kept per table for the browser session.

The following options are only available in Dashjoin Studio. They define how the narrow list version is populated.
The text properties are optional. If omitted, the platform chooses a table column to display in the respective slot.

* primaryText: column to be displayed on the first line of an entry
* secondaryText: column to be displayed on the second line
* tertiaryText: column to be displayed on the third line
* leftIcon: optional name of the column that contains the icon name

Tables allow the user to add filters to specific columns. If a filter value is provided,
the table will only show rows where the respective cell is equal to the filter value.
On database tables, these filters as well as sorting and paging are applied by the database.
Otherwise, the filters are only applied on the results. In turn, you can prefix the filter with one of these operators:

* < less than
* \> greater than
* <= less than or equal
* \>= greater than or equal
* <> not equal
* ~ contains substring (ignoring case)

With `"editable": true`, the cells can be edited like in a spreadsheet: the arrow and tab keys move, Enter or typing edits a cell, and Escape cancels.
Ranges can be copied and pasted as tab separated text. Each cell is edited according to the table's schema (type, format, options, ref, readOnly).
A database table saves the changed column of the record. Tables showing query or expression results need the following options (Dashjoin Studio only):

* onChange: runs for every changed cell with updatedRow (the row without its key), originalRow, and id (the key), e.g. `$update('northwind', 'PRODUCTS', id, updatedRow)`
* onCreate: expression tables only: shows a create button that runs this expression
* onDelete: expression tables only: rows can be selected and deleted. The expression runs per row with id, e.g. `$delete('northwind', 'PRODUCTS', id)`

The key of a row is the column with pkpos in the schema, otherwise ID or the first column ending with _ID.
Consider this example to edit the northwind employee table. Note that the onCreate expression must create a unique primary key (select max + 1) and also provide default values for the values required by the database constraints:

```json
{
  "widget": "table",
  "expression": "$all('northwind', 'EMPLOYEES')",
  "editable": true,
  "schema": { "properties": { "EMPLOYEE_ID": { "pkpos": 0 } } },
  "onChange": "$update('northwind', 'EMPLOYEES', id, updatedRow)",
  "onDelete": "$delete('northwind', 'EMPLOYEES', id)",
  "onCreate": "$create('northwind', 'EMPLOYEES', {'EMPLOYEE_ID': $adHocQuery('northwind', 'select max(EMPLOYEE_ID)+1 as X from EMPLOYEES').X, 'LAST_NAME': ' ', 'FIRST_NAME': ' '})"
}
```

Layouts created with earlier versions use the options hideColumns, filters, properties, onchange, oncreate, and ondelete. These are still read.

Examples: [dashjoin-demo: ref-tables.json](https://github.com/dashjoin/dashjoin-demo/blob/main/model/page/ref-tables.json),
[dashjoin-demo: ref-filters.json](https://github.com/dashjoin/dashjoin-demo/blob/main/model/page/ref-filters.json)

### text

Displays a simple text

* href: optional link target
* text: text to display
* icon: optional icon to display in front of the text

### tree

Displays a tree. The tree has one of the following sources:

* query with arguments: a recursive query. The roots are the result of the query with the given arguments, e.g. {'node': 2}. Opening a node runs the query again with the node's value (the first column) for that argument. The query typically has the form: select id from recursiveTable where fk=${node}. Without arguments, a query that has an argument starts at the key of the current record. This needs read access to the query catalog (admins), so for other users set the arguments, e.g. {'node': pk[0]}
* query without arguments: the rows of the query are the tree
* expression using the context field node: a recursive expression. The roots are the result of the expression with node = null, opening a node runs it again with node set to that node
* expression: the result is the whole tree, with children inside

Options:

* database: database to run the query on (default: config)
* query: catalog query
* arguments: the arguments of the query for the roots. They make a query tree recursive
* expression: allows configuring the widget via JSONata

Nodes of the form {text, href, icon, roles, children} are shown as links with an icon (roles restricts who sees them).
Any other value is shown like a table cell.

Example: [dashjoin-demo: ref-trees.json](https://github.com/dashjoin/dashjoin-demo/blob/main/model/page/ref-trees.json)

### upload

Imports files (.csv, .xlsx, .json, .sqlite) into a database. The platform detects tables, columns, and types, the user checks them
and creates new tables or appends to / replaces existing ones (see [Upload](user-interface.md#upload)).

* database: the database (default: the database whose page this is)
* text: label of the button (default: Upload data)

Example: [dashjoin-demo: Import.json](https://github.com/dashjoin/dashjoin-demo/blob/main/model/page/Import.json)

### uploadfile

Allows uploading files to the upload directory. Note that WebDAV must be turned on using the DASHJOIN_WEBDAV_ENABLED environment
variable (see Installation - Environment).
Uploading requires one of the roles listed in DASHJOIN_WEBDAV_ROLES (defaults to "admin"), and the target folder must be within
DASHJOIN_WEBDAV_ROOTS (defaults to "upload"). For instance, set DASHJOIN_WEBDAV_ROLES=admin,authenticated to allow uploads by API / non-admin users.

* allowFolderSelectionRecursive: Recursively get subdirectories
* preserveFolders: Preserve recursive folder structure at the destination

## Toolbar Widgets

These widgets are used in the app frame, i.e. in the dj-toolbar, dj-sidenav, and dj-header widgets (see the page widget above), but can be used on any page.

* toolbar: a row of widgets (children)
* spacer: pushes the following toolbar items to the right
* logo: the app's logo (setting logo-url) and / or name (setting logo-text), linking to the home page. Without either, it shows Dashjoin
* sidenav-switch: opens and closes the side navigation
* search: search box. It searches everywhere, and the results page allows narrowing down to a database or table. With the options database (and table), it searches only there, e.g. a customer search on a CRM page
* breadcrumbs: the page's breadcrumbs (option expression: instead of the page's breadcrumbs, a list of {text, href})
* heading: the page's title (option text: a `${...}` template instead of the page's title)
* locale-switch: language picker (if more than one locale is configured)
* dark-mode-switch: light / dark toggle; shown if the app supports dark mode (see [Administration](administration.md#ui-customizations))
* layout-edit-switch: turns the layout editor on and off (shown to administrators only)
* logout-button: sign out (option text: a label next to the icon)

## Reusable Layouts with Parameters

A config/widget record with a layout is a widget of its own: `{"widget": "<ID>"}` renders that layout in place.
The options set where it is used are its parameters. Inside the layout, expressions and `${...}` templates see them as widget.name.
The options title, card, class, style, roles, and if are not parameters; they apply to the frame around the widget as for any widget.

The parameters are documented in the record's parameters field (a JSON Schema). Default values apply when a parameter is left out:

```json
{
  "ID": "table-count",
  "parameters": {
    "type": "object",
    "properties": {
      "table": { "type": "string", "description": "Northwind table to count" },
      "label": { "type": "string", "default": "records" }
    }
  },
  "layout": {
    "widget": "container",
    "children": [
      { "widget": "markdown", "markdown": "**${widget.table}**" },
      { "widget": "display", "display": "$string($count($all('northwind', widget.table))) & ' ' & widget.label" }
    ]
  }
}
```

The widget is used as `{ "widget": "table-count", "table": "ORDERS", "label": "orders placed" }`.

Example: [dashjoin-demo: stat.json](https://github.com/dashjoin/dashjoin-demo/blob/main/model/widget/stat.json)

## Widgets from Earlier Versions

The following widgets of earlier versions are still read, but should no longer be used in new layouts:

* card: shown as a container with `"card": true` (its text becomes the title)
* actionTable: shown as a table widget whose properties are the table's actions
* datagrid: shown as an editable table widget (its columns become the table's columns and schema, idColumn its key)

The widget activity-status is ignored. The widgets input, layout-switch, and spreadsheet are no longer supported (see [Migrating to 8.0](migration.md)).
