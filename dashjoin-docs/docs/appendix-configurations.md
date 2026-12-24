# Appendix: Databases, Queries, Functions, and Configurations
## Query Catalog
### Query with permissions
a query on database 'dj/northwind' called 'group', executable for the 'authenticated' role
```json
{
  "ID" : "group",
  "database" : "dj/northwind",
  "query" : "SELECT CUSTOMERS.COUNTRY, COUNT(*) AS \"Number of Customers\" FROM CUSTOMERS GROUP BY CUSTOMERS.COUNTRY",
  "roles" : [ "authenticated" ],
  "type" : "read"
}
```
### Query with parameters
a query on database 'northwind' called 'list'. Parameters limit and offset can be passed to the query
```json
{
  "ID" : "list",
  "database" : "dj/northwind",
  "query" : "select * from CATEGORIES limit ${limit} offset ${offset}",
  "type" : "read",
  "arguments" : {
    "limit" : {
      "type" : "number",
      "sample" : "5"
    },
    "offset" : {
      "type" : "number",
      "sample" : "0"
    }
  }
}
```
### Calling a stored procedure
stored procedure 'sp' on database 'postgres' called with parameter 'test'
```json
{
  "ID" : "sp",
  "database" : "dj/postgres",
  "query" : "CALL my_sp('test')",
  "type" : "read"
}
```
## Databases
### Database connection
postgres database connection information with encrypted password
```json
{
  "name" : "postgres",
  "djClassName" : "org.dashjoin.service.SQLDatabase",
  "username" : "postgres",
  "url" : "jdbc:postgresql://localhost:5432/postgres",
  "ID" : "dj/postgres",
  "password" : "DJ1#\b/gbzX8DDZa1lVaiLat0HdX9cDST2KHJk"
}
```
### Database audit log trigger
sqlite database definition. The before-update trigger is called accordingly and logs an audit record to the table audit
```json
{
  "name" : "sqlite",
  "ID" : "dj/sqlite",
  "djClassName" : "org.dashjoin.service.SQLDatabase",
  "url" : "jdbc:sqlite:dashjoin-demo.db",
  "tables" : {
    "REQUESTS" : {
      "before-update" : "$create('db', 'audit', {'timestamp': $now(), 'user': user, 'operation': command, 'payload': object})"
    }
  }
}
```
### Database with initial create table
sqlite database definition with init script that contains: CREATE TABLE IF NOT EXISTS MY_TABLE(ID INT PRIMARY KEY, NAME VARCHAR(255))
```json
{
  "name" : "sqlite",
  "ID" : "dj/sqlite",
  "djClassName" : "org.dashjoin.service.SQLDatabase",
  "url" : "jdbc:sqlite:dashjoin-demo.db",
  "initScripts" : [ "upload/init.sql" ]
}
```
### Database with foreign key
sqlite database definition with a foreign key pointing to the CUSTOMERS table in the northwind database
```json
{
  "name" : "sqlite",
  "ID" : "dj/sqlite",
  "djClassName" : "org.dashjoin.service.SQLDatabase",
  "url" : "jdbc:sqlite:dashjoin-demo.db",
  "tables" : {
    "REQUESTS" : {
      "properties" : {
        "customer" : {
          "ref" : "dj/northwind/CUSTOMERS/CUSTOMER_ID"
        }
      }
    }
  }
}
```
### Database with foreign key array
postgres database definition with an array of foreign keys pointing to the CUSTOMERS table in the northwind database
```json
{
  "name" : "postgres",
  "djClassName" : "org.dashjoin.service.SQLDatabase",
  "username" : "postgres",
  "password" : "DJ1#\bApQHRIfZwu6WSIJrlI2aBqbMhnLRPlsg",
  "url" : "jdbc:postgresql://localhost:5432/postgres",
  "ID" : "dj/postgres",
  "tables" : {
    "test" : {
      "properties" : {
        "arr" : {
          "type" : "array",
          "items" : {
            "ref" : "dj/northwind/CUSTOMERS/CUSTOMER_ID",
            "type" : "string"
          }
        }
      }
    }
  }
}
```
### Database with record label
EMPLOYEES table defines the record label to be the LAST_NAME. All links and page titles for EMPLOYEE records use the LAST_NAME column as labels
```json
{
  "ID" : "dj/northwind",
  "name" : "northwind",
  "parent" : "dj",
  "djClassName" : "org.dashjoin.service.SQLDatabase",
  "url" : "jdbc:h2:mem:northwind",
  "tables" : {
    "EMPLOYEES" : {
      "dj-label" : "${LAST_NAME}"
    }
  }
}
```
### KnowledgeBase
Expose the RAG document knowledge base to the platform. It has the tables Document and Tag. Load documents with a standard ETL function into this database (see 'ETL into the RAG knowledge base'), list them with $all('kb', 'Document'). AIApp functions use the URL of the first KnowledgeBase as the AI service URL
```json
{
  "ID" : "dj/kb",
  "name" : "kb",
  "djClassName" : "com.dashjoin.ai.KnowledgeBase",
  "url" : "http://localhost:8001"
}
```
## Function Catalog
### Invoke
Function that adds two numbers passed in the argument object. It can be called via $call('add') or via REST
```json
{
  "ID" : "add",
  "djClassName" : "org.dashjoin.function.Invoke",
  "expression" : "{'result': x+y}",
  "roles" : [ "authenticated" ],
  "type" : "read"
}
```
### RestJson
Function that calls a web service. The fields of the function argument are used to construct the URL via from string template
```json
{
  "djClassName" : "org.dashjoin.function.RestJson",
  "url" : "https://api.geoapify.com/v1/geocode/search?street=${street}&postcode=${postcode}&city=${city}&country=${country}&apiKey=...",
  "method" : "GET",
  "contentType" : "application/json",
  "ID" : "address"
}
```
### Credentials
Encrypted credentials for OpenAI to be used in $curl and $chat functions
```json
{
  "ID" : "openai",
  "djClassName" : "org.dashjoin.function.Credentials",
  "username" : "Authorization",
  "password" : "DJ1#\b7Zw3EGtmVKaDuwwOtwXfWDG1y+awbon7WNQp9NmJ6EgUXEpYUMC8O7zRUw2kSnDxyATO0R3ke3NxjaT9zCwYyDGS5VDgYt/L",
  "apiKey" : true
}
```
### ETL
Extract load transform function. Loads the result of 'expression' into the database sqlite. The data is mapped using 'mappings'
```json
{
  "djClassName" : "com.dashjoin.function.ETL",
  "database" : "sqlite",
  "ID" : "misp",
  "type" : "write",
  "oldData" : "Delete All",
  "createSchema" : true,
  "mappings" : {
    "MISP_Event" : {
      "sourceTable" : "table",
      "extractColumn" : null,
      "extractKey" : null,
      "pk" : "uuid",
      "rowMapping" : null,
      "rowFilter" : null
    }
  },
  "expressions" : {
    "expression" : "$openJson(\"https://www.circl.lu/doc/misp/feed-osint/0b988513-9535-42f0-9ebc-5d6aec2e1c79.json\").Event.Attribute"
  }
}
```
### ETL into the RAG knowledge base
Loads documents for RAG (retrieval augmented generation) into the AI knowledge base. The knowledge base (djClassName com.dashjoin.ai.KnowledgeBase, here the database kb) is a normal Dashjoin database, so the standard ETL is used, not a custom function. The expression returns {'Document': [...]}. Each record has 'document' (a list with one object: 'name' = file name or URL, which becomes the document's path, and 'value' = base64 content) and optional 'tags'. Read files with $openText(url, 'BASE_64'). Text generated from other tables can be added with $base64encode(text). Keep createSchema false because the tables Document and Tag are fixed. Use oldData 'Ignore': documents are matched by name and only re-embedded if their content changed; 'Delete All' re-ingests everything. Run with $call('rag') and check with $all('kb', 'Document').
```json
{
  "djClassName" : "com.dashjoin.function.ETL",
  "ID" : "rag",
  "type" : "write",
  "database" : "kb",
  "createSchema" : false,
  "oldData" : "Ignore",
  "expressions" : {
    "expression" : "{'Document': [$ls('file:upload/kb')[folder = false].{'tags': ['manual'], 'document': [{'name': url, 'value': $openText(url, 'BASE_64')}]}, {'tags': ['faq'], 'document': [{'name': 'faq.md', 'value': $base64encode($join($all('sqlite', 'FAQ').('## ' & question & '\\n' & answer), '\\n\\n'))}]}]}"
  }
}
```
### Email
Configures an SMTP server
```json
{
  "djClassName" : "org.dashjoin.function.Email",
  "ID" : "email",
  "type" : "write",
  "properties" : {
    "mail.smtp.port" : "25"
  },
  "username" : "user",
  "password" : "DJ1#\btW06MCaBJjnRvgvGgTaTpQ=="
}
```
### Email
Sends email via Office 365 using OAuth2 (XOAUTH2) with the OAuth2Credentials function 'o365'
```json
{
  "djClassName" : "org.dashjoin.function.Email",
  "ID" : "email-o365",
  "type" : "write",
  "server" : "office365",
  "username" : "invoices@example.com",
  "oauth" : "o365"
}
```
### EmailInbox
Reads the Office 365 mailbox invoices@example.com via IMAP. Call with $call('inbox', {'unread': true}) to list unread messages
```json
{
  "djClassName" : "org.dashjoin.function.EmailInbox",
  "ID" : "inbox",
  "type" : "read",
  "server" : "office365",
  "username" : "invoices@example.com",
  "oauth" : "o365"
}
```
### OAuth2Credentials
OAuth2 client credentials of a Microsoft Entra ID app registration used to access Office 365 mailboxes
```json
{
  "djClassName" : "org.dashjoin.function.OAuth2Credentials",
  "ID" : "o365",
  "provider" : "microsoft",
  "tenant" : "example.onmicrosoft.com",
  "username" : "00000000-0000-0000-0000-000000000000",
  "password" : "DJ1#\btW06MCaBJjnRvgvGgTaTpQ=="
}
```
### MCPServer
Configures an MCP server
```json
{
  "djClassName" : "org.dashjoin.function.MCPServer",
  "ID" : "mcp",
  "url" : "https://mcp.notion.com/mcp",
  "username" : "Authorization",
  "password" : "DJ1#\b7Zw3EGtmVKaDuwwOtwXfWDG1y+awbon7WNQp9NmJ6EgUXEpYUMC8O7zRUw2kSnDxyATO0R3ke3NxjaT9zCwYyDGS5VDgYt/L",
  "apiKey" : true
}
```
### Receive
Function can be called by clients to feed data into a table. Basically an ETL where the extract part is done on the REST client
```json
{
  "ID" : "receive",
  "djClassName" : "org.dashjoin.mapping.Receive",
  "sample" : "{\"name\": \"tester\"}",
  "mappings" : {
    "REQUESTS" : {
      "sourceTable" : "table"
    }
  },
  "createSchema" : false,
  "database" : "sqlite"
}
```
### AIApp
Configures an AI application with system prompt, tools, and RAG
```json
{
  "ID" : "aia",
  "djClassName" : "com.dashjoin.ai.AIApp",
  "systemPrompt" : "You are a helpful assistant",
  "tools" : [ "time:get_current_time" ],
  "model" : "mistral",
  "documents" : [ "rag.txt" ]
}
```
## Configuration
### login configuration
Login configuration for ACME Corp. App. The login page is a layout with a welcome text and a sign-in form. Users can choose between the 'de' and 'en' locales. The default is the browser locale.
```json
{
  "defaultLocale" : "browser",
  "locales" : [ "en", "de" ],
  "layout" : {
    "widget" : "page",
    "children" : [ {
      "widget" : "markdown",
      "class" : "md:col-span-7",
      "markdown" : "## Welcome to the ACME Corp. App"
    }, {
      "widget" : "button",
      "title" : "Sign in",
      "class" : "md:col-span-5",
      "text" : "dj.signIn",
      "schema" : {
        "type" : "object",
        "required" : [ "username", "password" ],
        "properties" : {
          "username" : {
            "type" : "string",
            "title" : "dj.user",
            "autocomplete" : "username"
          },
          "password" : {
            "type" : "string",
            "title" : "dj.password",
            "writeOnly" : true,
            "autocomplete" : "current-password"
          }
        }
      },
      "onClick" : "$login(form.username, form.password)"
    } ]
  }
}
```
### sidenav-open
sidenav is closed by default
```json
{
  "ID" : "sidenav-open",
  "boolean" : false
}
```
### search-timeout-ms
Query timeout in milliseconds for queries issued when searching data. To disable the timeout, set to 0
```json
{
  "ID" : "search-timeout-ms",
  "integer" : 200
}
```
### prioritize-table-in-search
Tables in this list are searched first
```json
{
  "ID" : "prioritize-table-in-search",
  "list" : [ "EMPLOYEES" ]
}
```
### on-start
Expression to run when the system starts. Can be used to initialize the database, etc...
```json
{
  "ID" : "on-start",
  "string" : "$log('starting...')"
}
```
### on-login
Expression run whenever a user logs in. In this example, only allow the admin user to login
```json
{
  "ID" : "on-login",
  "string" : "email != 'admin@localhost' ? $error('Only user admin allowed')"
}
```
### logo-url
specifies the logo to show in the toolbar
```json
{
  "ID" : "logo-url",
  "string" : "/assets/logo.svg"
}
```
### logo-text
specifies the app name to show in the toolbar (next to the logo-url image, or alone)
```json
{
  "ID" : "logo-text",
  "string" : "Northwind Traders"
}
```
### include-table-in-search
Only search the EMPLOYEES table
```json
{
  "ID" : "include-table-in-search",
  "list" : [ "EMPLOYEES" ]
}
```
### homepage
Page to open after the user logs in
```json
{
  "ID" : "homepage",
  "string" : "/page/Info"
}
```
### exclude-table-from-search
Do not search the EMPLOYEES tables
```json
{
  "ID" : "exclude-table-from-search",
  "list" : [ "EMPLOYEES" ]
}
```
### exclude-database-from-search
do not search the sqlite database
```json
{
  "ID" : "exclude-database-from-search",
  "list" : [ "sqlite" ]
}
```
### i18n
Specify german translations for strings appearing in the app
```json
{
  "ID" : "de",
  "map" : {
    "Search Results" : "Suchergebnisse"
  }
}
```
### database-search-query
Configures searches on the northwind DB to use the query 'search' from the query catalog (select * from EMPLOYEES where LAST_NAME like CONCAT(${search}, '%'))
```json
{
  "ID" : "database-search-query",
  "map" : {
    "northwind" : "search"
  }
}
```
### autocomplete-timeout-ms
sets the timeout for autocomplete queries to 1 second
```json
{
  "ID" : "autocomplete-timeout-ms",
  "integer" : 1000
}
```
### all-timeout-ms
Query timeout in milliseconds for queries issued when browsing data. To disable the timeout, set to 0.
```json
{
  "ID" : "all-timeout-ms",
  "integer" : 1000
}
```
### single-session
Limits how many devices a user can be logged in on at the same time. The newest login wins: when a user exceeds maxSessions (default 1), the oldest session is logged out. Users in one of the exemptRoles (e.g. technical users or webhooks) are not restricted. The feature is off as long as no value is set (type json)
```json
{
  "ID" : "single-session",
  "type" : "json",
  "json" : {
    "maxSessions" : 1,
    "exemptRoles" : [ "webhook" ]
  }
}
```
### lint
App-wide settings of the lint ($djLint and the Lint page, /page/Lint): the unused rule is switched off and unknown widget properties are reported as errors instead of warnings. Severities are error, warning or hint. The rule IDs are shown in brackets at the end of each finding on the Lint page. The arguments of a $djLint call override this setting
```json
{
  "ID" : "lint",
  "type" : "json",
  "json" : {
    "ignore" : [ "unused" ],
    "severity" : {
      "unknown-property" : "error"
    }
  }
}
```
### tenantusers
user@example.org is allowed (active) on the platform and is in the role 'authenticated'
```json
{
  "ID" : "user@example.org",
  "active" : true,
  "roles" : [ "authenticated" ]
}
```
### tenantusers
Sets the 'homepage' variable (the initial page after login) to '/page/test' for user@example.org (overrides the global and role setting for 'homepage')
```json
{
  "ID" : "user@example.org",
  "properties" : {
    "homepage" : "/page/test"
  }
}
```
### dj-role
defines the role 'admin'. Sets the 'homepage' variable (the initial page after login) is set to '/page/Info' for all users in this role (overrides the global setting 'homepage')
```json
{
  "ID" : "admin",
  "properties" : {
    "homepage" : "/page/Info"
  }
}
```
### platform-url
Platform URL to be used from the AI service
```json
{
  "ID" : "platform-url",
  "string" : "http://localhost:8080"
}
```
### exception-mapper
Error messages containing the key are replaced with the value
```json
{
  "ID" : "exception-mapper",
  "map" : {
    "ERROR: duplicate key value violates unique constraint \"Prompt_pkey\"" : "This ID is already in use. Please use another one."
  }
}
```
### de
Contains I18N mappings. Use any ISO 3166-1 alpha-2 code instead of 'de'
```json
{
  "ID" : "de",
  "map" : {
    "Home" : "Start"
  }
}
```
### label-columns
the record label of tables without dj-label: the first of these columns the table has; empty: the record's ID
```json
{
  "ID" : "label-columns",
  "list" : [ "name", "title", "label", "reference" ]
}
```
