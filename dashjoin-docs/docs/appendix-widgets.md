# Appendix: Widgets
## display widget simple value
Used to visualize the result of any jsonata expression. Here, we display the value of the session variable x
```json
{
  "widget" : "display",
  "display" : "variable.x"
}
```
## display widget current database record
Used to visualize the result of any jsonata expression. Here, we display the current record on an instance page
```json
{
  "widget" : "display",
  "display" : "value"
}
```
## display widget UI state
Used to visualize the result of any jsonata expression. Here, we display current URL, theme (light/dark), screen width, and location info
```json
{
  "display" : "[href, theme, width, loc]",
  "widget" : "display"
}
```
## display widget showing object
Used to visualize the result of any jsonata expression. Here, we display the current time as a key-value list
```json
{
  "widget" : "display",
  "display" : "{'time': $now()}"
}
```
## display widget showing link
Used to visualize the result of any jsonata expression. Here, we display a link to a record in the database
```json
{
  "display" : "{'database': 'northwind', 'table': 'EMPLOYEES', 'pk': [2]}",
  "widget" : "display"
}
```
## display widget showing table
Used to visualize the result of any jsonata expression. Here, we display a list of objects as a table
```json
{
  "display" : "[{'x':1, 'y':1}, {'x':2, 'y':2}]",
  "widget" : "display"
}
```
## display widget showing an image
if the object has exactly the key 'img' (with optional width and height), the result is displayed as an HTML image with the value of the img field being used as the image src attribute
```json
{
  "display" : "{'img': 'https://dashjoin.com/img/fav.png'}",
  "widget" : "display"
}
```
## display widget showing a hyperlink
if the object has exactly the key 'href' or the keys 'href' and 'label', the object is displayed as a hyperlink
```json
{
  "display" : "{'href':'http://dashjoin.com', 'label':'DJ Homepage'}",
  "widget" : "display"
}
```
## display widget showing a hyperlink
links to another page in the app are app paths - for instance, the href '/page/Info' links to the Info page (classic '/#/page/Info' links still work)
```json
{
  "display" : "{'href':'/page/Home', 'label':'Home'}",
  "widget" : "display"
}
```
## display widget on dashboard page
shows how a display widget is added on a dashboard page
```json
{
  "ID" : "test",
  "layout" : {
    "widget" : "page",
    "children" : [ {
      "display" : "{'database': 'northwind', 'table': 'EMPLOYEES', 'pk': [2]}",
      "widget" : "display"
    } ]
  }
}
```
## display widget on instance page
shows how a display widget is added on a database instance page
```json
{
  "name" : "sqlite",
  "ID" : "dj/sqlite",
  "djClassName" : "org.dashjoin.service.SQLDatabase",
  "url" : "jdbc:sqlite:dashjoin-demo.db",
  "tables" : {
    "REQUESTS" : {
      "instanceLayout" : {
        "widget" : "page",
        "children" : [ {
          "display" : "$now()",
          "widget" : "display"
        } ]
      }
    }
  }
}
```
## display widget on table page
shows how a display widget is added on a table page
```json
{
  "name" : "sqlite",
  "ID" : "dj/sqlite",
  "djClassName" : "org.dashjoin.service.SQLDatabase",
  "url" : "jdbc:sqlite:dashjoin-demo.db",
  "tables" : {
    "REQUESTS" : {
      "tableLayout" : {
        "widget" : "page",
        "children" : [ {
          "display" : "$now()",
          "widget" : "display"
        } ]
      }
    }
  }
}
```
## display widget with JSON keys containing special characters
SQL queries create JSON with field names 'table.column'. In JSONata, enclose the field name in backticks (`)
```json
{
  "display" : "$adHocQuery('sqlite', 'select ID from REQUESTS').`REQUESTS.ID`",
  "widget" : "display"
}
```
## display widget with formats and icons
the schema describes how the keys of an object (or the columns of a table via items.properties) are shown: title, icon, format (uri, email, date, date-time, time, currency:EUR, percent, number:2), contentMediaType image/... and options
```json
{
  "widget" : "display",
  "display" : "{'total': 1234.5, 'since': '2024-01-15', 'web': 'https://dashjoin.com'}",
  "schema" : {
    "properties" : {
      "total" : {
        "format" : "currency:EUR",
        "icon" : "payments"
      },
      "since" : {
        "format" : "date",
        "title" : "Customer since"
      },
      "web" : {
        "format" : "uri"
      }
    }
  }
}
```
## container widget for authenticated role
Provides a logical container for its children. This example displays children only if the user in the the role 'authenticated'
```json
{
  "roles" : [ "authenticated" ],
  "widget" : "container"
}
```
## container widget conditionally showing contents
Provides a logical container for its children. This example displays children only if the jsonata expression is true
```json
{
  "if" : "email = 'admin@localhost'",
  "widget" : "container"
}
```
## container widget showing contents for each value
Provides a logical container for its children. This example shows the child for each value of the foreach expression
```json
{
  "foreach" : "[1..5]",
  "widget" : "container",
  "children" : [ {
    "display" : "value",
    "widget" : "display"
  } ]
}
```
## container widget on a card
Shows its children on a card. Any widget can be shown on a card with 'card': true
```json
{
  "widget" : "container",
  "card" : true,
  "title" : "My card",
  "children" : [ {
    "widget" : "text",
    "text" : "Hello"
  } ]
}
```
## container widgets side by side
Widgets are placed on a 12 column grid. The class md:col-span-6 makes a widget take half the width from medium screens up (on phones, all widgets are full width)
```json
{
  "widget" : "page",
  "children" : [ {
    "widget" : "text",
    "text" : "left",
    "class" : "md:col-span-6"
  }, {
    "widget" : "text",
    "text" : "right",
    "class" : "md:col-span-6"
  } ]
}
```
## expansion widget shows children in an expansion panel
Provides a logical container for its children and shows them in an expansion panel
```json
{
  "text" : "Open Me",
  "widget" : "expansion"
}
```
## stepper widget displays its children as a wizard
shows its children as the steps of a wizard. The step shown (from 0) is the session variable step, which the children set with $setVariable
```json
{
  "widget" : "stepper",
  "children" : [ {
    "title" : "One",
    "text" : "Next",
    "onClick" : "$setVariable('step', variable.step + 1)",
    "widget" : "button"
  }, {
    "title" : "Two",
    "text" : "Back",
    "onClick" : "$setVariable('step', variable.step - 1)",
    "widget" : "button"
  } ]
}
```
## tabs widget displays its children as tabs
displays its children in a tab container which allows selecting the current tab on top
```json
{
  "widget" : "tabs",
  "children" : [ {
    "title" : "First",
    "widget" : "text"
  } ]
}
```
## button widget
shows a button to trigger an action with an optional set of inputs. This example prints the contents of the form input
```json
{
  "widget" : "button",
  "onClick" : "form.name",
  "schema" : {
    "type" : "object",
    "properties" : {
      "name" : {
        "type" : "string"
      }
    }
  }
}
```
## button widget: Dynamically compute form fields
schemaExpression is an expression that computes JSON Schema which in turn defines the form fields dynamically
```json
{
  "schemaExpression" : "{'properties':{'name': {'type':'string'}}}",
  "onClick" : "form.name",
  "widget" : "button"
}
```
## button widget: show a form field conditionally
oneOf defines fields that depend on the value of a discriminator field ('type'). Each branch names its value with const. The form shows the discriminator as a select and the fields of the matching branch
```json
{
  "widget" : "button",
  "onClick" : "form",
  "schema" : {
    "type" : "object",
    "properties" : {
      "type" : {
        "type" : "string"
      }
    },
    "oneOf" : [ {
      "title" : "Circle",
      "properties" : {
        "type" : {
          "const" : "circle"
        },
        "radius" : {
          "type" : "number"
        }
      }
    }, {
      "title" : "Square",
      "properties" : {
        "type" : {
          "const" : "square"
        },
        "side" : {
          "type" : "number"
        }
      }
    } ]
  }
}
```
## button widget: computing select options
The button form has a select field to input 'id'. The select options are computed from the database
```json
{
  "widget" : "button",
  "onClick" : "form.id",
  "schema" : {
    "type" : "object",
    "properties" : {
      "id" : {
        "widget" : "select",
        "options" : "$all('northwind', 'EMPLOYEES').{'value': EMPLOYEE_ID, 'label': LAST_NAME}"
      }
    }
  }
}
```
## button widget: foreign key field
ref makes the field hold the key of a record: it shows the records' labels and searches the table while typing
```json
{
  "widget" : "button",
  "onClick" : "$read('northwind', 'EMPLOYEES', form.employee)",
  "schema" : {
    "type" : "object",
    "properties" : {
      "employee" : {
        "type" : "integer",
        "ref" : "dj/northwind/EMPLOYEES/EMPLOYEE_ID"
      }
    }
  }
}
```
## button widget: form layout and validation
fields are placed on a 12 column grid via class. required lists the mandatory fields. writeOnly hides the input
```json
{
  "widget" : "button",
  "onClick" : "form",
  "schema" : {
    "type" : "object",
    "required" : [ "user" ],
    "properties" : {
      "user" : {
        "type" : "string",
        "class" : "md:col-span-6"
      },
      "password" : {
        "type" : "string",
        "writeOnly" : true,
        "class" : "md:col-span-6"
      },
      "email" : {
        "type" : "string",
        "format" : "email"
      }
    }
  }
}
```
## button widget: confirmation and refresh
asks before running, changes data, and makes all widgets read their data again
```json
{
  "widget" : "button",
  "text" : "Delete requests",
  "onClick" : "$confirm('Delete all requests?') ? ($adHocQuery('sqlite', 'delete from REQUESTS'); $refresh(); 'deleted')"
}
```
## create widget
Shows a form on the database table page to create a new database record. columns lists the fields shown (in this order), schema adds hints per field over the table's metadata
```json
{
  "name" : "sqlite",
  "ID" : "dj/sqlite",
  "djClassName" : "org.dashjoin.service.SQLDatabase",
  "url" : "jdbc:sqlite:dashjoin-demo.db",
  "tables" : {
    "REQUESTS" : {
      "tableLayout" : {
        "widget" : "page",
        "children" : [ {
          "widget" : "create",
          "columns" : [ "ID", "name", "submitted" ],
          "schema" : {
            "properties" : {
              "name" : {
                "title" : "Request",
                "widget" : "textarea"
              }
            }
          }
        } ]
      }
    }
  }
}
```
## edit widget
Shows a form on the instance page to edit or delete the instance. columns lists the fields shown (in this order), schema adds hints per field over the table's metadata
```json
{
  "name" : "sqlite",
  "ID" : "dj/sqlite",
  "djClassName" : "org.dashjoin.service.SQLDatabase",
  "url" : "jdbc:sqlite:dashjoin-demo.db",
  "tables" : {
    "REQUESTS" : {
      "instanceLayout" : {
        "widget" : "page",
        "children" : [ {
          "widget" : "edit",
          "columns" : [ "ID", "name", "submitted" ],
          "schema" : {
            "properties" : {
              "name" : {
                "title" : "Request",
                "widget" : "textarea"
              }
            }
          }
        } ]
      }
    }
  }
}
```
## variable widget
Shows a form that sets session variables. This example sets the variable 'field'
```json
{
  "widget" : "variable",
  "schema" : {
    "type" : "object",
    "properties" : {
      "field" : {
        "type" : "number"
      }
    }
  }
}
```
## aichat widget
chat widget that allows you to react to user inputs and file uploads. this example answers (without AI) by simply repeating what the user asks. the chat is initialized with a simple message
```json
{
  "onChat" : "newMessage.content",
  "expression" : "{'messages': [{'role': 'assistant', 'content': 'I am a parrot'}]}",
  "widget" : "aichat"
}
```
## aichat widget
chat widget that allows you to react to user inputs and file uploads. this example calls a AIApp function called aia
```json
{
  "onChat" : "$sse('aia', $append(messages, newMessage))",
  "widget" : "aichat"
}
```
## analytics widget
displays the results of a SQL query as a chart or table. Allows placing filters on the widget that the user can set when viewing the widget. The database, table, columns, and filter fields determine the SQL query: in this case, it is 'select user, count(ID) from REQUESTS where submitted >= ?' on the database 'sqlite'. Possible filter input widgets are: text, slider, switch, date, select, and selectmultiple.
```json
{
  "columns" : [ {
    "name" : "user",
    "aggregation" : "GROUP_BY"
  }, {
    "name" : "ID",
    "aggregation" : "COUNT"
  } ],
  "filter" : [ {
    "name" : "submitted",
    "operator" : ">=",
    "input" : "date"
  } ],
  "database" : "sqlite",
  "table" : "REQUESTS",
  "chart" : "bar",
  "widget" : "analytics"
}
```
## chart widget
displays a chart based on a query or expression. the first column is used as labels for the X-axis. The second column holds the Y-Values. This example shows the results of the 'group' query from the query catalog run on the northwind database. The chart is a bar chart.
```json
{
  "database" : "northwind",
  "query" : "group",
  "chart" : "bar",
  "widget" : "chart"
}
```
## chart widget
displays a chart based on a query or expression. the first column is used as labels for the X-axis. The second column holds the Y-Values. This example uses a JSONata expression to compute a table using two columns in order to display it as a line chart.
```json
{
  "chart" : "line",
  "expression" : "[{'name':'joe', 'age':11}, {'name':'jane', 'age': 22}]",
  "arguments" : "",
  "widget" : "chart"
}
```
## chart widget
chart with Chart.js options, which are merged over the defaults (see https://www.chartjs.org/docs/latest/configuration/)
```json
{
  "widget" : "chart",
  "query" : "orders-over-time",
  "database" : "northwind",
  "chart" : "bar",
  "chartOptions" : {
    "elements" : {
      "bar" : {
        "backgroundColor" : "green"
      }
    },
    "plugins" : {
      "title" : {
        "display" : true,
        "text" : "Orders in February"
      }
    },
    "scales" : {
      "y" : {
        "min" : 0
      }
    }
  }
}
```
## diagram widget
displays a boxes and lines diagram where each box represents a database record. The expression 'nodes' computes the boxes. The fields database, table, and id denote the database record (in the example an EMPLOYEE). Optionally, you can specify the box label (data.label) and the box position (position.x and position.y)
```json
{
  "nodes" : "$all('northwind', 'EMPLOYEES').{'database': 'northwind', 'table': 'EMPLOYEES', 'id': EMPLOYEE_ID, 'data': {'label': LAST_NAME}}",
  "edges" : "$all('northwind', 'EMPLOYEES').{'source': EMPLOYEE_ID, 'target': REPORTS_TO}",
  "widget" : "diagram"
}
```
## edit related widget
Allows editing related records of a database record. In this example, the order instance page allows editing all the order details directly. The link between the tables is established via the 'prop' field, which contains the column ID of the foreign key
```json
{
  "ID" : "dj/northwind",
  "name" : "northwind",
  "djClassName" : "org.dashjoin.service.SQLDatabase",
  "url" : "jdbc:h2:mem:northwind",
  "tables" : {
    "ORDERS" : {
      "instanceLayout" : {
        "widget" : "page",
        "children" : [ {
          "columns" : [ "ORDER_ID", "PRODUCT_ID", "UNIT_PRICE", "QUANTITY", "DISCOUNT" ],
          "prop" : "dj/northwind/ORDER_DETAILS/ORDER_ID",
          "widget" : "editRelated"
        } ]
      }
    }
  }
}
```
## graph widget
display a directed labelled graph showing the result of a GQL graph query
```json
{
  "nodes" : "$adHocQueryGraph('northwind', 'match p=(x:EMPLOYEES)-[:REPORTS_TO]->(y) return p').p",
  "widget" : "graph"
}
```
## graph widget
display a directed labelled graph showing the nodes specified by a JSONata expression. Initially, this graph has no edges
```json
{
  "nodes" : "$all('northwind', 'EMPLOYEES').EMPLOYEE_ID.{  'database': 'northwind',  'table': 'EMPLOYEES',  'pk': [$]}",
  "widget" : "graph"
}
```
## html widget
Allows you to specify HTML. The context expression can be used to inject dynamic content into the HTML via the template ${context}. You can also provide JavaScript functions that can be called from your HTML code (e.g. function 'go')
```json
{
  "title" : "HTML Widgets",
  "html" : "<html lang=\"en\"><style>.card {padding:2em;background:#fff;border-radius:1em;box-shadow:0 4px 12px rgba(0,0,0,.1);text-align:center}</style><body><div class=\"card\"><h1>Hello 👋</h1><p><button onclick='go()'>${context.x}</button></p></div></body></html>",
  "context" : "{'x': 'Hello World!'}",
  "script" : "function go(){alert('Hi')}",
  "widget" : "html"
}
```
## icon widget
shows a material icon with an optional link (href) and tooltip text
```json
{
  "icon" : "verified_user",
  "href" : "/page/Home",
  "tooltip" : "tooltip text",
  "widget" : "icon"
}
```
## links widget
on an instance page, shows links to all other related records and the corresponding table page
```json
{
  "widget" : "links"
}
```
## map widget showing a list of addresses
The address can be as simple as 'jp' for Japan, or it can be a specific street address. The widget chooses the appropriate center and zoom level automatically
```json
{
  "display" : "['paris', 'berlin']",
  "widget" : "map"
}
```
## map widget showing a specific address with a popup linking to a record
Using the points field, you can specify a popup which display the data like the display widget. In this case, we show a link to a database record
```json
{
  "display" : "{'points': [{'address': 'London','popup': {'database': 'northwind','table': 'CUSTOMERS','pk': [ 'AROUT' ]}}]}",
  "widget" : "map"
}
```
## markdown widget
shows markdown that can be fed dynamic content via the 'context' JSONata expression
```json
{
  "markdown" : "# Hello ${user} ${context}",
  "context" : "42",
  "widget" : "markdown"
}
```
## mdxeditor widget
a WYSIWYG markdown editor with actions in its toolbar. 'actions' maps labels to expressions (a button) or to a set of labels and expressions (a menu). The expressions see markdown, selection, and menuItem and return {'markdown': ...} or {'selection': ...} to change the text
```json
{
  "markdown" : "# Hello ${user} ${context}",
  "context" : "42",
  "widget" : "mdxeditor",
  "actions" : {
    "longer operation" : "($progress('working'); $sleep(1000))",
    "Label" : {
      "alert popup" : "$alert('selection: ' & selection & '. markdown: ' & markdown)",
      "upper case" : "{'selection': $uppercase(selection)}"
    }
  }
}
```
## table widget
shows the result of a query. this example uses mode auto which chooses a mobile friendly table layout when viewed on small devices
```json
{
  "mode" : "auto",
  "database" : "northwind",
  "query" : "group",
  "widget" : "table"
}
```
## table widget
shows the result of a JSONata expression as a table
```json
{
  "expression" : "[{'x':1}]",
  "widget" : "table"
}
```
## table widget with actions
shows the result of an expression. 'actions' maps button labels to expressions that are run on the selected rows (in the context field 'selected')
```json
{
  "widget" : "table",
  "expression" : "$all('sqlite', 'REQUESTS')",
  "actions" : {
    "print" : "selected.$echo($)"
  }
}
```
## table widget on a database table
shows the records of a database table (paged and sorted by the database). columns sets the shown columns and their order, schema sets formats, hidden columns (the user can show them) and initial filters
```json
{
  "widget" : "table",
  "database" : "northwind",
  "table" : "ORDERS",
  "columns" : [ "ORDER_ID", "CUSTOMER_ID", "ORDER_DATE", "FREIGHT", "SHIP_COUNTRY" ],
  "schema" : {
    "properties" : {
      "FREIGHT" : {
        "format" : "currency:USD",
        "filter" : "> 100"
      },
      "SHIP_COUNTRY" : {
        "hidden" : true
      }
    }
  }
}
```
## table widget: editable
Displays the result of a JSONata expression as an editable table. onDelete (context 'id' contains the primary key of the row to be deleted), onChange (updatedRow contains the changed row), and onCreate (in this example, the code computes a new unique primary key by running select max(id) from table). The key column is marked with pkpos in the schema
```json
{
  "widget" : "table",
  "expression" : "$all('northwind', 'EMPLOYEES')",
  "editable" : true,
  "schema" : {
    "properties" : {
      "EMPLOYEE_ID" : {
        "pkpos" : 0
      }
    }
  },
  "onChange" : "$update('northwind', 'EMPLOYEES', id, updatedRow)",
  "onDelete" : "$delete('northwind', 'EMPLOYEES', id)",
  "onCreate" : "$create('northwind', 'EMPLOYEES', {'EMPLOYEE_ID': $adHocQuery('northwind', 'select max(EMPLOYEE_ID)+1 as X from EMPLOYEES').X, 'LAST_NAME': ' ', 'FIRST_NAME': ' '})"
}
```
## text widget
shows a simple static text
```json
{
  "text" : "Hello World!",
  "widget" : "text"
}
```
## text widget
shows a hyperlink with an icon in front
```json
{
  "href" : "/page/Home",
  "text" : "Homepage",
  "icon" : "home",
  "widget" : "text"
}
```
## tree widget
shows a tree using a recursive query 'orgchart'. The query has an argument and is run again with the node's value every time a node is opened in the tree view
```json
{
  "widget" : "tree",
  "query" : "orgchart",
  "database" : "northwind"
}
```
## tree widget
shows a static tree that is suitable for a side navigation. The tree nodes can provide an icon, text, href, and nested child nodes
```json
{
  "expression" : "[{'text': 'Menu', 'icon': 'person', 'children': [{'text': 'Info', 'icon': 'info', 'href': '/page/Info'}, {'text': 'Home', 'icon': 'home', 'href': '/page/Home'}]}]",
  "widget" : "tree"
}
```
## uploadfile widget
Allows uploading files to the upload directory. Note that WebDAV must be turned on using the DASHJOIN_WEBDAV_ENABLED environment variable
```json
{
  "widget" : "uploadfile"
}
```
## page widget with frame
the page is the root of every layout. frame sets the toolbar, sidebar, and header around it (false hides a region) and the page and browser tab titles. onRender runs when the page opens, before its widgets
```json
{
  "widget" : "page",
  "frame" : {
    "sidebar" : false,
    "title" : "Orders of ${variable.customer}",
    "tabTitle" : "${title} · Northwind"
  },
  "onRender" : "$setVariable('customer', 'ALFKI')",
  "children" : [ {
    "widget" : "text",
    "text" : "Hello"
  } ]
}
```
## upload widget
imports files (.csv, .xlsx, .json, .sqlite) into a database: the platform detects tables, columns and types, the user checks them and creates new tables or appends to / replaces existing ones
```json
{
  "widget" : "upload",
  "database" : "sqlite"
}
```
## search widget
a search box. With database (and table), it searches only there
```json
{
  "widget" : "search",
  "database" : "northwind",
  "table" : "CUSTOMERS"
}
```
## toolbar widget
a row of widgets, as used in the app frame (config/widget dj-toolbar)
```json
{
  "widget" : "toolbar",
  "children" : [ {
    "widget" : "logo"
  }, {
    "widget" : "sidenav-switch"
  }, {
    "widget" : "icon",
    "icon" : "home",
    "href" : "/",
    "tooltip" : "Home"
  }, {
    "widget" : "spacer"
  }, {
    "widget" : "search"
  }, {
    "widget" : "locale-switch"
  }, {
    "widget" : "dark-mode-switch"
  }, {
    "widget" : "logout-button"
  } ]
}
```
## react component widget
a custom widget written in React: the config/widget record model/widget/my-widget.json loads its source from my-widget.tsx. The widget is then used as {'widget': 'my-widget'}
```json
{
  "ID" : "my-widget",
  "layout" : {
    "widget" : "react-component",
    "source-pointer" : "tsx"
  }
}
```
