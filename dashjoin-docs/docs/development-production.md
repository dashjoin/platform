# Development / Production

If you use a Dashjoin system in production, we do not recommend making configuration changes
like defining new queries or registering new user roles using the editors on the production
system. Instead, you can setup multiple development systems where these changes are
developed and tested.

## Dashjoin Studio

The most convenient way to setup a development system is by using the Dashjoin Studio container.
This container includes all the required tools and setup.
To start the container, run:

```
docker run -p 8080:8080 -p 8081:8081 -e DJ_ADMIN_PASS=djdjdj dashjoin/studio
```

If you would like to work on an existing app that is located on a Git repository, also specify the DASHJOIN_HOME and
DASHJOIN_APPURL parameters (see section automatic Git checkout below)

```
docker run -p 8080:8080 -p 8081:8081 -e DJ_ADMIN_PASS=djdjdj -e DASHJOIN_HOME=dashjoin-demo -e DASHJOIN_APPURL=https://github.com/dashjoin/dashjoin-demo dashjoin/studio
```

Dashjoin Studio works like the platform container, but offers an additional service:
on port 8081, it allows connecting a browser based integrated development environment to the container.

To open Dashjoin Studio, navigate to port 8081 of the container (e.g. http://localhost:8081).
To log in, please use the password you specified for the admin user (djdjdj in our examples).
This opens VS Code in your browser. For more information about VS Code, please refer to
[this documentation](https://code.visualstudio.com/docs).

The project that is open in VS Code represents the app you are writing.
Adding a query in the query catalog, for example, will create a JSON file in
model/dj-query-catalog. If you change the file in VS Code, the change will be
visible immediately in the query catalog as well.

### App Folder Structure

The app contains the following folders:

* assets: any media that should be available via http(s)://<app url>/assets (without login, so never put anything private there). Some files have a special meaning:
  * theme.css: the app's style (colors, fonts, dark mode, see [Administration](administration.md#ui-customizations))
  * logincfg.json: the login page, languages, and OpenID providers (see [Administration](administration.md))
  * manifest/manifest.json: installing the app on the users' devices (see below)
  * lib: third party JavaScript libraries used by custom widgets (see below)
* model
  * dj-config: Contains any system configuration
  * dj-database: All connected databases and any table and record page layouts. If a database JSON file is open in the editor, you can test connecting to it via the "Connect to this database" button at the top of the file
  * dj-function: All functions defined on the functions page. Also offers the ability to "Run this function". Note that passing parameters to the function is not supported. You can use the JSONata notebook for this.
  * dj-library: All functions of the [JSONata function library](concepts.md#jsonata-function-library) along with their unit tests
  * dj-query-catalog: All queries in the catalog. Offers the "Run this query" and "Run this query metadata" commands. Note that passing query parameters is not supported. You can use the JSONata notebook for this.
  * dj-role: All roles defined in the system
  * page: All app dashboard pages. Offers the "Open this page in the browser" button.
  * tenantusers: All tenant users
  * widget: Custom widgets: reusable layouts, React widgets (a JSON file plus a .tsx file with the source), and the app frame (toolbar, sidebar, header)
* upload: this folder can contain files that can be accessed from JSONata functions like openJson("file:upload/...")
* test: frontend tests (see [Testing](#testing))
* widgets: the sources of pre-built widgets (see [Pre-built Widgets with npm Packages](#pre-built-widgets-with-npm-packages))

### Source Control

If you would like to commit and publish your changes to the production system, you can
switch to the source control tab on the left. The usual workflow is to:

* review your changes in the diff editor
* stage your change by adding the file via the + icon
* entering a message describing your change and committing the change
* publishing your change to the remote Git repository

For more details, please refer to [this guide](https://code.visualstudio.com/docs/sourcecontrol/overview).

## Installing the App on the Users' Operating Systems

Dashjoin Apps can be accessed via the web on desktop and mobile devices. In some situations, it may be useful
to install an App on the users' operating systems (Windows, MacOS, iOS, Android, etc.). This might enable some
offline capabilities, preserve logon sessions, or simplify quick access using the App icon on the homescreen.

Dashjoin supports this functionality out of the box by serving this default manifest:

```
{
    "name": "Dashjoin",
    "short_name": "Dashjoin",
    "start_url": "/",
    "display": "standalone",
    "display_override": ["fullscreen", "minimal-ui"],
    "id": "dashjoin",
    "background_color": "#fff",
    "theme_color": "#1976d2",
    "description": "Rapidly Build Apps Driven by Data and AI",
    "dashjoin": {
        "show_install_dialog": false
    },
    "icons": [
        {
            "src": "djlogo192.webp",
            "type": "image/webp",
            "sizes": "192x192",
            "purpose": "any"
        },
        {
            "src": "djlogo512.png",
            "type": "image/png",
            "sizes": "512x512",
            "purpose": "any"
        }
    ],
	"screenshots": [
		{
			"src": "djscreenshot.avif",
			"sizes": "1200x627",
			"type": "image/avif"
		},
		{
			"src": "djscreenshot.avif",
			"sizes": "1200x627",
			"type": "image/avif",
            "form_factor": "wide"
		},
		{
			"src": "djscreenshot.avif",
			"sizes": "1200x627",
			"type": "image/avif",
            "form_factor": "narrow"
		}
	]
}
```

The installation process depends on your operating system and browser. The Chrome browser for instance,
displays an "Install" icon to the right of the URL textfield. Safari requires you to click the "share"
button and select "Add to Dock". You can customize the manifest by changing the default values above and
saving the file in assets/manifest/manifest.json. If you set the show_install_dialog flag to true,
the app will display installation instructions depending on your device and browser.

## Adding Custom JavaScript

Dashjoin provides an extension point that allows you to add JavaScript to your app.
This might be required if you would like to add features like Google Analytics to your app.
The UI loads the file "assets/extensions/main.js" of your app as a JavaScript module when it starts (also on the login page).
The platform provides an empty default, so your app only needs this file if it adds something:

```
// Module for web site extensions
place your JS code here (without script tags)
```

## Developing a Custom Widget

Dashjoin layouts are built from JSON. Prefer the built-in widgets and [reusable layouts](widget-reference.md#reusable-layouts-with-parameters).
If no built-in widget fits, you can write your own widget in [React](https://react.dev/).
The widget is stored in the app like any other configuration and is compiled in the browser, so no build or deployment step is required.

### Adding a new Widget

A widget is a record in config/widget. In the app folder, this is two files. First, the record model/widget/my-widget.json:

```json
{
  "ID": "my-widget",
  "layout": {
    "widget": "react-component",
    "source-pointer": "tsx"
  }
}
```

Second, the source in model/widget/my-widget.tsx (the source-pointer loads the source from this file).
If you create the widget via the REST API, send the source inline in the field "source" instead.

The source is an ES module. Its default export is the widget component, which gets the widget's JSON configuration as the parameter "widget":

```tsx
import { useExpression } from '@dashjoin/sdk';
import { Card, CardContent, ErrorBox, Loading, Value } from '@dashjoin/ui';

export default function MyWidget({ widget }) {
  const { data, isLoading, error } = useExpression(widget.expression);
  if (isLoading) return <Loading />;
  if (error) return <ErrorBox error={error} />;
  return <Card className="py-4"><CardContent className="px-4"><Value data={data} /></CardContent></Card>;
}
```

A widget can import only the following modules, not arbitrary npm packages or URLs:

Module | Contents
---|---
@dashjoin/sdk | the SDK functions listed below
@dashjoin/ui | the UI components listed below
react, react-dom | the React instance of the application (hooks, createPortal). JSX needs no React import
leaflet | [Leaflet](https://leafletjs.com/) 1.9 maps, including its CSS
chart.js, chart.js/auto | [Chart.js](https://www.chartjs.org/) 4 (chart.js/auto registers all chart types)
marked | the [marked](https://marked.js.org/) Markdown parser (for data, use renderMarkdown from the SDK)

A library is loaded when a widget uses it for the first time, so it does not slow down pages without such a widget.
Importing any other module fails with an error that lists the available ones.
To use another library, see [Adding a 3rd Party Library](#adding-a-3rd-party-library).

Widgets written before imports were supported export a function that receives React, the SDK, and the UI components and returns the component.
This style keeps working. A source counts as an ES module if it contains an import statement.

```tsx
export default ({ React, sdk, ui }) =>
  function MyWidget({ widget }) {
    const { data } = sdk.useExpression(widget.expression);
    return <ui.Value data={data} />;
  };
```

The widget is used like any other widget:

```json
{
  "widget": "my-widget",
  "title": "Number of pages",
  "expression": "$count($all('config', 'page'))"
}
```

Changes to the source are picked up when the browser window gets the focus again.
Note that widgets run with the user's session. Only admins and developers should be able to write config/widget.

### The SDK

The SDK (import from '@dashjoin/sdk') offers the following functions:

Function | Description
---|---
useExpression(expr, {cached}) | evaluates a JSONata expression and returns {data, isLoading, error}
useTemplate(text, contextExpr?) | renders `${...}` templates
useRunExpression() | returns a function (expr, extraContext) => Promise, e.g. to run an expression on a click
useDjQuery({database, query, arguments, cached}) | runs a query from the query catalog
useSchema(db, table), useRecord(db, table, id) | table metadata and records
useScope() | {value, schema} of the current page (e.g. the record on a record page) or foreach item
useLoc(), useVariable(), useProfile() | location, session variables, the current user
useDjNavigate(), useRefresh(), notify(msg, type) | navigation, reading all data again, notifications
useTranslate(), useLocale() | translating texts and the current locale (see [I18N](i18n.md))
useLibrary(url, globalName?) | loads a third party library from assets/lib once
api | REST client (read, all, create, update, remove, query, expression, search)
href(db, table, id?) | link to a table or record
escapeHtml(text), sanitize(html), renderMarkdown(md) | turn data into HTML safely

The UI components (import from '@dashjoin/ui') are Button, Card, CardHeader, CardTitle, CardContent, Badge, Input, Textarea, Select, Label,
the Table components, Skeleton, Alert, Icon (a Material icon name), Value (renders any data like the display widget),
DataTable, AppLink, Loading, ErrorBox, and Widget.

Widget renders any other widget from its JSON, exactly as if it were in the layout:

```tsx
<Widget widget={{ widget: 'button', text: 'Run', onClick: "$notify('done')" }} />
```

If the layout nests widgets inside yours, they are passed as children. Render `{children}` where they belong.

Consider the following rules when writing a widget:

* Use colors only via the theme's tokens, e.g. the classes bg-primary, text-muted-foreground, or `var(--primary)` in inline styles. This way, the widget follows the app's theme and dark mode
* Only a guaranteed set of Tailwind classes is available to widgets (grid / flex layout, gap / padding / margin 0-8, text sizes, font weights, token colors, borders, radius). Use inline styles for anything else
* Never put data into HTML yourself (innerHTML or dangerouslySetInnerHTML with values from records, queries, expressions, or the user), since a value like `<img src=x onerror=...>` would run as code in every viewer's browser. Show values as text (`<span>{value}</span>`) or with Value. If you need markup, use renderMarkdown or sanitize after escapeHtml for every inserted value
* Use AppLink or useDjNavigate() for links

### Adding a 3rd Party Library

Let's assume we have a database containing chemical molecules. One of the columns contains the [SMILES string](https://en.wikipedia.org/wiki/Simplified_molecular-input_line-entry_system).
We're going to write a widget that draws a 2D representation of the molecule based on this information.
For this example, we'll use [smilesDrawer](https://github.com/reymond-group/smilesDrawer).

smilesDrawer is not among the modules a widget can import. Instead, put the library's browser build into the app folder, with the version in the file name,
e.g. assets/lib/smiles-drawer-2.1.7.min.js (keep its license file next to it). Then load it in the widget with useLibrary:

```tsx
import { useEffect, useRef } from 'react';
import { useLibrary } from '@dashjoin/sdk';
import { Loading } from '@dashjoin/ui';

export default function Smiles({ widget }) {
  // a classic script: returns window.SmilesDrawer (an ES module, .mjs, would be returned as its namespace)
  const SmilesDrawer = useLibrary('/assets/lib/smiles-drawer-2.1.7.min.js', 'SmilesDrawer');
  const svg = useRef(null);
  useEffect(() => {
    if (SmilesDrawer && svg.current) new SmilesDrawer.SmiDrawer().draw(widget.text || 'C', svg.current, 'light');
  }, [SmilesDrawer, widget.text]);
  if (!SmilesDrawer) return <Loading />;
  return <svg ref={svg} style={{ width: 300, height: 300 }} />;
}
```

The widget gets its configuration in the parameter "widget". Here, widget.text contains the SMILES string.
Store the record model/widget/smiles.json (with "source-pointer": "tsx") and the source in model/widget/smiles.tsx.
Now we can create a test page and add the widget with the following parameters in order to [see the molecule in all its glory](https://en.wikipedia.org/wiki/Simplified_molecular-input_line-entry_system#/media/File:Beta-D-Glucose.svg):

```json
{
    "widget": "smiles",
    "title": "Glucose",
    "text": "OC[C@@H](O1)[C@@H](O)[C@H](O)[C@@H](O)[C@H](O)1"
}
```

You could compute the SMILES string via JSONata instead, using useExpression. This allows reading SMILES data from a DB or a RESTful web service.

Each library URL is loaded once and shared by all widgets. Prefer ES module builds (.mjs) and libraries that draw into a DOM node, canvas, or SVG.
Do not load libraries from CDNs in production: files in assets are versioned in git, served from the same origin, and work offline.

The demo application has examples of both ways on its "React widgets" reference page:
[dashjoin-demo: price-sales.tsx](https://github.com/dashjoin/dashjoin-demo/blob/main/model/widget/price-sales.tsx) imports Chart.js to draw a bubble chart,
and [dashjoin-demo: delivery-signature.tsx](https://github.com/dashjoin/dashjoin-demo/blob/main/model/widget/delivery-signature.tsx) loads [signature_pad](https://github.com/szimek/signature_pad) from assets/lib.
[dashjoin-demo: product-label.tsx](https://github.com/dashjoin/dashjoin-demo/blob/main/model/widget/product-label.tsx) draws a barcode with a library from assets/lib in the older style.

### Pre-built Widgets with npm Packages

useLibrary works for libraries that draw into a DOM node. A React component library from npm (a date picker, a rich text editor, a QR code component) needs the application's React instance,
and a widget that grows beyond one file benefits from a regular build. Such a widget is built on the developer's machine and the result is committed to the app folder.
The source is the same kind of ES module as above, in its own folder with a package.json listing its npm dependencies:

```tsx
// widgets/product-qr/index.tsx
import QRCode from 'react-qr-code';
import { href, useExpression } from '@dashjoin/sdk';
import { AppLink, Loading } from '@dashjoin/ui';

export default function ProductQr({ widget }) {
  const { data: product } = useExpression(widget.expression);
  if (!product) return <Loading />;
  const link = href('northwind', 'PRODUCTS', product.PRODUCT_ID);
  return <div><QRCode value={location.origin + link} size={112} /><AppLink href={link}>{product.PRODUCT_NAME}</AppLink></div>;
}
```

Build it in the app folder (add widgets/*/node_modules/ to .gitignore):

```bash
cd widgets/product-qr && npm install && cd ../..
npx @dashjoin/widget-build product-qr
```

The build writes assets/widgets/product-qr/index.&lt;hash&gt;.mjs (and a .css file if the widget imports CSS), removes the previous build, and points the widget record at it:

```json
{
  "ID": "product-qr",
  "layout": {
    "widget": "react-component",
    "module": "/assets/widgets/product-qr/index.0556a0d9.mjs"
  }
}
```

npm packages and your own files are bundled. The modules from the table above (react, @dashjoin/sdk, @dashjoin/ui, leaflet, ...) are not: the widget uses the ones of the application,
so hooks, JSONata via useExpression, the session, and the page context work as in any other widget. Use --watch to rebuild on every save; the UI picks up a new build when the browser window gets the focus.
Commit the build output. Do not edit the record of a pre-built widget in Studio, since the next build overwrites it.
The demo application's "React widgets" page shows [dashjoin-demo: widgets/product-qr](https://github.com/dashjoin/dashjoin-demo/blob/main/widgets/product-qr/index.tsx).

### Customizing the Platform UI

Most parts of the user interface that required changes to the platform in earlier versions are now configuration:

* the login page is a layout in assets/logincfg.json (see [Administration](administration.md))
* the legal notice (cookie banner) is a layout in assets/logincfg.json as well (see [I18N](i18n.md))
* the toolbar, sidebar, and header are the widgets dj-toolbar, dj-sidenav, and dj-header (see the [widget reference](widget-reference.md#page))
* colors, fonts, and component styles are defined in assets/theme.css (see [Administration](administration.md#ui-customizations))

## Multi Line JSON

Markdown, queries, and JSONata expressions can be hard to read if they are stored in JSON files.
You can externalize strings in separate text files which are linked
from the JSON data as follows:

test.json:

```
{
  "ID": "test",
  "query-pointer": "0.sql"
}
```

test.0.sql:

```
select * from test
  where id=4
```

These two files are equivalent to:

test.json:

```
{
  "ID": "test",
  "query": "select * from test\n  where id=4"
}
```

You can use this mechanism anytime when you're editing the files manually.
When making changes via the platform, by default, every string that contains a line break is externalized.

This is controlled by the "externalize-config-strings" setting. It is a list of entries of the form "table: key", where
key is the (possibly nested) key containing the string, and * stands for all tables or for all strings with a line break.
The default is "\*: \*". To externalize only the queries of the query catalog and widget markdown on pages, for instance,
replace it with the entries "dj-query-catalog: query" and "page: markdown". A key that is listed by name is always externalized,
even if the string has a single line only.

## Deploying an App to Production

On the production system, there are three ways of deploying an application:

### Upload to the Configuration Database

You can upload an entire model folder to the config DB. On the database page, select "Configuration Database".
Open the "Database Management" tab and select "Upload". Select the model folder there and either append or replace
the contents of the config database.

### Automatic Git Checkout

You can specify the DASHJOIN_APPURL environment variable and have it point to your app repository.
Upon startup, the system will perform a git clone if the model folder is empty or a git pull if the model has content already.
Set DASHJOIN_GIT_PULL=false to disable the pull on startup (the initial clone is still performed).
For repositories that require credentials, use the DASHJOIN_GIT_USER and DASHJOIN_GIT_TOKEN environment variables (see below).
Please refer to the [demo application](https://github.com/dashjoin/dashjoin-demo) for an example of how to run
Dashjoin with the demo application installed.
If the git operation fails (e.g. due to incorrect credentials or illegal filenames), the platform will log the error and resume the startup process.

#### Private GitHub Repositories

If you would like to launch an App that is stored in a private GitHub repository, you can use
a [personal access token](https://docs.github.com/en/authentication/keeping-your-account-and-data-secure/managing-your-personal-access-tokens).
Assign the right to clone the repository to the token and specify it via the
DASHJOIN_GIT_USER and DASHJOIN_GIT_TOKEN environment variables:

```
DASHJOIN_APPURL=https://github.com/org/project
DASHJOIN_GIT_USER=user
DASHJOIN_GIT_TOKEN=token
```

Do not put credentials into DASHJOIN_APPURL itself: the URL is stored in the .git/config file
of the model folder. The environment variables keep the token out of it.

### Manual App Installation

Last but not least, you can also copy the app into the Dashjoin working directory using other means
before starting the platform. 
If you are using containers, you can mount the model folder under /deployments/model.

## Specifying Development Resources

Resources like databases and REST endpoints are critical resources when working with Dashjoin.
Therefore, it is quite common to use different sets of resources for development and production.
During development, you can use [environment](installation.md/#environment)
variables to specify alternative values for url, username, hostname, port, database, and password to be used for functions and databases as follows:

* dashjoin.database.NAME OF THE DATABASE.url: URL to use to connect to the database (overrides the url field in the DB's json file)
* dashjoin.function.NAME OF THE FUNCTION.url: URL to use to connect to the REST service (overrides the url field in the function's json file)

To change the username / password, simply replace url with username / password in the examples above.
Note that the development passwords are provided in plain text.

## Testing

Tests are an important asset to ensure the quality of your app. An app has two kinds of tests:

* Backend tests check the app's logic: for one object, a given input yields the expected output. They are defined inline on the model objects (currently the JSONata function library) and run on the platform
* Frontend tests check flows: what users click and see, and that the result reaches the database. They are located in the test folder of the app and run in a browser

As a rule of thumb: if a test can be stated as "this input gives that output" for one object, write a backend test next to the object.
If it needs a page, a click, or several objects working together, write a frontend test, but don't test the backend logic there again.

### Backend Tests

A function in the [JSONata function library](concepts.md#jsonata-function-library) can define test cases
(model/dj-library/discount.json):

```json
{
  "ID": "discount",
  "expression": "function($total) { $total >= 1000 ? $total * 0.9 : $total >= 100 ? $total * 0.95 : $total }",
  "tests": [
    { "description": "5% from 100", "parameters": [200], "expected": 190 },
    { "description": "10% from 1000", "parameters": [1000], "expected": 900 }
  ]
}
```

The tests are run via "Run Test Suite" on the function's page, or "Run All Test Suites" on the function library page (/table/config/dj-library).
The Lint page (see the general information page) also checks every layout and expression of the app for errors.

### Frontend Tests

Frontend tests drive the user interface in a browser using [Playwright](https://playwright.dev) and check the results in the database via the REST API.
The app only contains the tests; there is nothing to install or configure:

```
my-app/
  model/
  assets/
  test/
    orders.spec.ts
```

```ts
import { expect, test } from '@dashjoin/test';

test('create a category', async ({ dj }) => {
  await dj.login();
  await dj.goTable('northwind', 'CATEGORIES');
  const id = await dj.freeId('northwind', 'CATEGORIES', 20000, 32000);
  const form = dj.widget('New Record');                    // widget title or id from the layout
  await form.getByLabel(/^CATEGORY_ID/).fill(String(id));
  await form.getByLabel(/^CATEGORY_NAME/).fill(dj.mark('Test', 15));
  dj.track('northwind', 'CATEGORIES', id);                 // deleted after the test
  await form.getByRole('button', { name: /create/i }).click();
  await expect(dj.toast()).toContainText(/created/i);
  expect(await dj.read('northwind', 'CATEGORIES', id)).toMatchObject({ CATEGORY_ID: id });
});
```

The helper dj offers the following functions, in addition to everything Playwright offers (page, expect, locators):

Function | Description
---|---
dj.login() | signs in as the user DJ_USER
dj.goPage(id), dj.goTable(db, table), dj.goRecord(db, table, id) | navigation
dj.widget(idOrTitle) | a widget on the page, identified by its title or widget id
dj.toast() | the newest notification
dj.read, dj.query, dj.expression | backend checks as the test user
dj.create(db, table, id, record), dj.track(db, table, id) | test data, deleted after the test
dj.mark(text, maxLength), dj.freeId(db, table, min, max), dj.runId | recognizable test data and free keys

Examples: [dashjoin-demo: test](https://github.com/dashjoin/dashjoin-demo/tree/main/test)

### Running the Tests

In the app folder, run (Node 20+ and Google Chrome are required; npx fetches the test runner and Playwright once):

```bash
DJ_URL=https://staging.example.com DJ_USER=... DJ_PASSWORD=... npx @dashjoin/test
npx @dashjoin/test report      # HTML report with traces of failed tests
```

The command first runs the backend tests on the platform, then the frontend tests. If a backend test fails, the frontend tests are skipped.
Options:

* --backend-only: run only the backend tests (also the case if the app has no test folder)
* --no-backend: run only the frontend tests
* --all: run the frontend tests even if a backend test fails
* any Playwright option, e.g. -g "dashboard" or --headed

Tests may run against a copy of production data. Consider the following rules:

* Use a dedicated test user with only the roles the tests need. Never run tests against production
* Register everything a test creates with dj.create (via the API) or dj.track (created in the UI), so it is deleted after the test
* Mark test data with dj.mark and pick keys with dj.freeId
* Assert relatively ("the record I created reads back", "one more than before"), never fixed numbers

## Start Expression

The platform allows defining an expression that is run whenever the platform starts. This expression can be defined via the
on-start setting in the system configuration. A typical use case is setting up the database and maybe running an ETL.
Let's assume a "create table if not exists MyTable(...)" is located in the query catalog under the name "create" and
an ETL job is defined as "etl", the following expression would create the table and run the ETL job:

```
(
  $query('postgres', 'create');
  $call('etl');
)
```

The expression is run with admin credentials. Any errors are ignored and the result is logged to the console.

## App Customization

Assume you have two instances of an app running, but you would like
to customize the app name shown in the toolbar. One approach would be to fork the repository, change the setting there and
start the second instance using the new app URL. This works, but it is a bit cumbersome to handle subsequent
changes in both repositories. For small changes, you can use the startup expression. The expression is called
with the value of the DASHJOIN_ONSTART environment variable string: {"onStart": VALUE}.
Let's assume, every instance gets its app name. We can use the start expression to set the name:

```
$update('config', 'dj-config', 'logo-text', {'string': onStart})
```

### Serving Different Web Assets per App Instance

A request for /assets/&lt;file&gt; is answered from the first of these folders that has the file:

1. the instance's folder: DASHJOIN_WEBROOT/assets/&lt;file&gt; (only if DASHJOIN_WEBROOT is set)
2. the app's folder: DASHJOIN_HOME/assets/&lt;file&gt;
3. the platform's defaults (logincfg.json, theme.css, favicon.ico, manifest/manifest.json, ...)

So any default is overridden by a file of the same name in the app's assets folder.
If your app instances need to have different login configs, favicons, or other web assets such as logos,
give each instance a folder with an assets subfolder that holds only the files that differ:

```
assets
  logincfg.json
  theme.css
  instance1
    assets
      logincfg.json
      logo.png
  instance2
    assets
      logincfg.json
      logo.png
```

The second instance can be launched with this environment variable:

```
DASHJOIN_WEBROOT=assets/instance2
```

If DASHJOIN_HOME is set, please prepend it as follows:

```
DASHJOIN_HOME=MYHOME
DASHJOIN_WEBROOT=MYHOME/assets/instance2
```

Files in these folders are public. Browsers check for changes on every page load, so a changed file shows without a restart.
