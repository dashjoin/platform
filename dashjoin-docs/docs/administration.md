# Administration

This section describes administration and operating procedures for the Dashjoin platform.
See [appendix](appendix-configurations.md) for examples. 

## Configuration Changes

A system is defined by the following configurations: Dashboards, layout pages, user roles, registered databases, and functions.
These settings are stored in the configuration database. For the open source version, this data is kept on the file system
in the model folder. In the docker container, this folder is located under /deployments/model. For locally installed
systems, this folder can be found under USER_HOME/.dashjoin/model.

## The Login Page

The login page is configured via a file named ```/assets/logincfg.json``` in the app folder.
It is the only configuration that can be read before the user is logged in. The file contains:

```text
{
    "layout": { ... },                       // the login page as a widget layout (see below)
    "defaultLocale": "en",                   // default I18N locale to use, choose "browser" to select the browser's preferred locale
    "locales": ["en", "de"],                 // languages supported by the app; with more than one, a language picker is shown
    "i18n": { ... },                         // texts and translations for the login page and the legal notice (see the I18N section)
    "openIdConfigs": [],                     // OpenID provider configurations such as Entra ID, Okta, Keycloak, etc. (see below)
    "emailLoginEnabled": false,              // without a layout: show the user / password form even if OpenID providers are configured - this can also be enabled by adding "?admin" to the login URL
    "autoLogin": { "timeout": 2000 },        // sign in with a provider without a click (see below)
    "favicon": "/assets/images/favicon.svg", // the browser tab's icon (default: the Dashjoin icon)
    "legalLayout": { ... }                   // the legal notice (cookie banner) as a widget layout, false for none (see the I18N section)
}
```

The login page is a normal layout. Signing in is a button with a form whose action is the function $login(username, password):

```json
{
  "layout": {
    "widget": "page",
    "class": "flex min-h-svh flex-col justify-center p-4 md:p-6",
    "children": [
      { "widget": "markdown", "class": "md:col-span-7", "markdown": "## Welcome\n\n![logo](/assets/images/logo.svg)" },
      {
        "widget": "button", "title": "Sign in", "class": "md:col-span-5", "text": "dj.signIn",
        "schema": {
          "type": "object",
          "required": ["username", "password"],
          "properties": {
            "username": { "type": "string", "title": "dj.user", "autocomplete": "username", "class": "col-span-12" },
            "password": { "type": "string", "title": "dj.password", "writeOnly": true, "autocomplete": "current-password", "class": "col-span-12" }
          }
        },
        "onClick": "$login(form.username, form.password)"
      }
    ]
  }
}
```

$login signs in and returns to the page that required the login. A wrong password shows an error.
Without a layout, the login page shows a default sign-in form. A layout without $login (or $loginWith) gets that form appended.
The platform ships a logincfg.json with a default layout which you can use as a starting point.

Since there is no session yet, nothing on the login page may need the backend: no queries, no expressions evaluated on the backend,
no custom widgets from config/widget, and no translations from the configuration database.
Use the widgets text, markdown, html, icon, container, expansion, toolbar, spacer, locale-switch, and dark-mode-switch,
and buttons calling $login, $loginWith, $register, or $resetPassword.
The app's style (assets/theme.css) applies to the login page as well.
Example: [dashjoin-demo: logincfg.json](https://github.com/dashjoin/dashjoin-demo/blob/main/assets/logincfg.json)

Apps created for earlier versions configure the login page via the keys signInTabText, icon, backgroundImage, primaryColor,
providers, registrationEnabled, passwordResetEnabled, and guestLoginEnabled. If the file has no layout, a login page is created from these keys.

### First-Time Setup

On a platform without users, the login page shows the setup page instead of the sign-in form (also available under /setup).
There, you choose a user name and password for the first admin user.

## Configuring OpenID

The Dashjoin platform can be setup to delegate identity management to an OpenID provider such as Microsoft Azure AD (now Entra ID), Okta, Auth0 or Keycloak,
or social identity providers like Google, Github etc.

### Registering the Dashjoin Application

The first step is to register the Dashjoin application in your OpenID management console.
This [example](https://docs.microsoft.com/en-us/azure/active-directory/develop/quickstart-register-app) explains the process
for Azure AD. Register the redirect URL "https://dashjoin-app.example.com/auth-callback" (or "https://dashjoin-app.example.com/rest/auth/oidc/callback" if you use the server flow, see below).

### Configuring the OpenID Provider in Dashjoin

The information you gathered from registering your application in the previous step can be added in the openIdConfigs array of logincfg.json as shown in the
following Azure AD example:

```json
{
    ...
    "openIdConfigs": [
        {
            "name": "Company SSO",
            "config": {
                "issuer": "https://login.microsoftonline.com/.../v2.0",
                "clientId": "...",
                "scope": "openid profile email"
            }
        }
    ],
    "layout": {
        "widget": "page",
        "children": [
            { "widget": "button", "text": "Sign in with Company SSO", "onClick": "$loginWith('Company SSO')" }
        ]
    }
}
```

This config fields are defined as follows:

* name: the name of the provider, used by $loginWith(name)
* issuer: URL of the IDM issuing authorizations
* clientId: ID of the registered application in the IDM
* scope: scopes are used by an application during authentication to authorize access to a user's details
* flow: "spa-pkce" (default): the provider redirects to /auth-callback and the browser redeems the code with its PKCE verifier (the provider's token endpoint must allow CORS).
  "server": the platform redeems the code itself (register /rest/auth/oidc/callback as the redirect URL)
* customEndSessionUri: logout URL of the provider, if the provider does not publish one (e.g. auth0)

Only issuer and clientId are required. The platform builds the redirect URL from its own address, so the fields redirectUri and postLogoutRedirectUri of earlier versions are ignored.
Either way, the result is the platform's session, and the app continues on the page that required signing in.
Signing out also ends the session at the provider.

Without a layout, the login page shows a button for every provider. The user / password form is only shown if emailLoginEnabled is true, or if the URL has "?admin" (to allow a local admin to log in if the OpenID login fails).

### Signing in Automatically

If users only sign in via a provider, the login page can start this without a click. The key autoLogin in logincfg.json defines:

* timeout: milliseconds to wait before signing in (0: right away)
* target: the provider: {"key": 1} is the position in openIdConfigs (starting with 0), {"provider": "Company SSO"} is the name of the provider.
  Without target, the first entry of openIdConfigs is used

```json
{
    "autoLogin": { "timeout": 2000, "target": { "provider": "Company SSO" } }
}
```

If the URL has "?admin", the login page does not sign in automatically, so a local admin can still log in.

### Creating and Assigning Application Roles

* After the application is registered within the IDM and the IDM made known to the application, you need to define
the roles an IDM user has within the application. On Azure AD, this is the "App roles" dialog. Note that these roles must match
the role names defined in the Dashjoin platform. The IDM must be configured to emit the groups as role claims. On Azure AD, this is done in the "Token configuration" dialog.

### Adding the Open ID Config to the Platform

* Option 1: 

The login config can be stored in the app as
```/assets/logincfg.json```

This is the easiest and usually preferred method.

But note that all app developers with write rights can make changes to this file.

As the login config is highly relevant to security, make sure to validate its content and verify who has made changes.

If this is not acceptable, you can also use the next option.

* Option 2:

Alternatively, you can store the file in the installed Dashjoin platform, outside of the app.

The Open ID configuration must be stored as 
```
META-INF/resources/assets/logincfg.json
```
relative to the current working directory of the platform.

Note that the current working directory depends on the OS and the way the platform is installed / started.

The locations on different operating systems are listed in the sections "Installed Dashjoin application", "Dashjoin container", and "Dashjoin PaaS Cloud" further below.

#### Installed Dashjoin application


- On Windows, the default location is
```
C:\Users\<username>\AppData\Local\Dashjoin\META-INF\resources\assets\logincfg.json
```

- On Linux and MacOS, store the file relative to the location Dashjoin is launched (current working directory).
I.e. if the platform is launched from ```/home/dashjoin```, store the config at
```
/home/dashjoin/META-INF/resources/assets/logincfg.json
```

- On MacOS, you need to launch the application manually from a terminal, otherwise the working directory is ```/``` which does not allow to store the config.
The executable of the application is by default located at
```
/Applications/Dashjoin.app/Contents/MacOS/Dashjoin
```

#### Dashjoin container

The current working directory in the container is ```/deployments```.
Use the Docker -v option to mount logincfg.json to ```/deployments/META-INF/resources/assets/logincfg.json```

Command Line Example:
```
docker run --rm -p 8080:8080 -v /my/path/to/logincfg.json:/deployments/META-INF/resources/assets/logincfg.json:ro dashjoin/platform
```

* Dashjoin PaaS Cloud

[please send an email](https://dashjoin.com/#contact) to request the change.

### Multifactor authentication (MFA)

To use MFA, configure an OpenID provider or a social identity provider that has MFA enabled.


## Query / Expression Performance

When hooking up large databases, you might have to perform some performance tuning in order for the platform to scale.
The query and expression performance page (/table/config/dj-query-performance) is linked from the main database page and helps you
with this task. It shows recent query statistics in a table. The columns are defined as follows:

* query: shows the JSONata expression or the query that was run along with the database prefixed
* type: 
  * jsonata: JSONata expression evaluation
  * key: determining possible foreign key autocomplete values
  * search: the toolbar search 
  * query: the query editor, tables or charts
  * all: the all records table view
  * read: read from an instance page
  * update: update from an instance page 
  * create: create from a table page or the upload feature
  * delete: delete from an instance page or the upload feature
* lastRun: the time the query was last run
* count: how often was the query run
* errorCount: of these, how often did an error occur (e.g. a timeout)
* lastError: the last error message
* totalTimeMs: the runtime in milliseconds all query runs took combined
* lastTimeoutMs: optional timeout set for the last run
* lastLimit: optional limit set for the last run (does not include limits in the query)
* averageTimeMs: the average time a query evaluation took in milliseconds

The table helps you to identify queries with long runtimes. Possible remedies are:

### Creating Database Indices

All key columns should be indexed in the database in order to avoid full table sweeps
when a record is accessed by its key.

### Specific Search Queries

By default, Dashjoin will perform searches on all database tables which can be a very costly
operation. If a database contains more data, you can either opt out of it being searched, or
you can associate a query from the catalog to be used. For instance, you might want employees
to be searchable by firstname or lastname, but other tables are not relevant for searches.
In this case, you can define the following query:

```sql
select ID, NAME 
from EMP 
where NAME like concat(${search}, '%')
```

You can also use union queries to search over multiple tables. Note that in this case,
the query needs to project table, id, match:

```sql
select 'EMP', ID, NAME from EMP where NAME=${search}
union 
select 'PRJ', ID, NAME from PRJ where NAME=${search}
```

Note that the query must have a single parameter "search" in order to be used this way.
The platform will run this query by replacing the search parameter with the contents of the search field.

### Including / Excluding Tables and Databases from Searches

Besides custom queries, you can also include or exclude tables from
searches using the system configuration page (/table/config/dj-config).

### Prioritizing Results

Using the configuration setting "prioritize-table-in-search", you can instruct the system
which tables are to be searched first. Results from these tables will appear further
up in the search results.

### Global Timeout Settings

Finally, the system configuration page allows setting some global constraints that prevent
"rogue" queries to deteriorate the overall system and database performance.
Please see the descriptions on the system configuration page (/table/config/dj-config) for more details.

## UI Customizations

The system configuration page (/table/config/dj-config) allows defining some UI settings that are applied globally to all UI pages. The settings allow controlling the following aspects of the UI:

* homepage:	Application home page that is displayed when home is pressed and after login
* on-login:	Expression to be evaluated upon login - it typically sets session variables via setVariable
* sidenav-open:	Side navigation is open initially (changes applied after next login)
* logo-url: URL of the logo to display in the toolbar
* logo-text: App name to display in the toolbar (next to the logo-url image, or alone)
* label-columns: Record label of tables without dj-label: the first of these columns the table has; empty: the ID

Colors, fonts, the corner radius, the width of the side navigation, and dark mode support are not settings.
They are defined in the app's `assets/theme.css` file (see below).

Note that these customizations can be overwritten or applied to roles also.
If you'd like to change the homepage for role authenticated only, navigate to /resource/config/dj-role/authenticated
and in the properties field, enter "homepage" and your desired page, e.g. /page/AuthenticatedHome.

The customizations can also be applied to an individual OpenID user only via the tenant users table.
If you'd like to change the homepage for user joe@example.org, navigate to
/resource/config/tenantusers/joe%40example.org and again use the properties field.

### Theme

The app's look is defined in one file: assets/theme.css in the app folder. The UI loads it at startup (before login, so the login page has the same style)
and again when the browser window gets the focus, so changes show up without a reload. No build is required.
If the file is missing, the platform's default style applies.

The file has two parts. First, design tokens: CSS variables for colors, the corner radius, the font, and the width of the side navigation,
in `:root { ... }` for light mode and `:root.dark { ... }` for dark mode.
All components use these variables, so changing --primary changes every element that uses the primary color:

```css
:root      { --primary: #1976d2; --radius: 4px; --dj-font: Roboto, Helvetica, Arial, sans-serif; --sidebar-width: 16rem; }
:root.dark { --primary: #90caf9; --background: #121212; }
```

The available variables include --background, --foreground, --primary, --primary-foreground, --secondary, --muted, --muted-foreground,
--accent, --destructive, --border, --input, --ring, --card, and --radius. Any CSS color can be used.

Second, component styles for what a variable cannot express (shadows, button text, the app bar).
These rules may only use the following stable hooks, never the CSS class names of the UI (they change between versions):

Hook | Element
---|---
`[data-slot=button]` with `[data-variant=default \| outline \| ghost \| secondary \| destructive \| link]` | buttons
`[data-slot=card]`, `card-header`, `card-title`, `card-content` | cards
`[data-slot=input]`, `select`, `textarea`, `label`, `table`, `badge` | form fields, tables
`[data-slot=app-header]`, `app-sidebar`, `app-main`, `app-user` | the app frame
`[data-slot=login]` | the login page
`section[data-widget=chart]`, `section[data-title="..."]` | one widget in a layout
`[data-widget=table] [data-column=FREIGHT]` | one column of a table
`.dark` | dark mode (on the html element)

For example, the following rules give the app a Material look: cards with shadows instead of borders, uppercase buttons, and a blue app bar:

```css
[data-slot=button] { text-transform: uppercase; letter-spacing: .02857em; font-weight: 500; }
[data-slot=card] { border: 0; box-shadow: 0 2px 1px -1px rgb(0 0 0 / .2), 0 1px 1px rgb(0 0 0 / .14), 0 1px 3px rgb(0 0 0 / .12); }
[data-slot=app-header] { background: var(--primary); color: var(--primary-foreground); }
```

Example: [dashjoin-demo: theme.css](https://github.com/dashjoin/dashjoin-demo/blob/main/assets/theme.css)

To ship a font, put the font files into assets/fonts and add an @font-face rule.

### Dark Mode

The app supports dark mode if its theme.css declares the standard color-scheme property, next to the dark colors:

```css
:root { color-scheme: light dark; }
```

The mode is then the user's choice from the dark mode switch in the toolbar, or the operating system's preference.
The browser remembers the choice. Switching back to the operating system's mode forgets it, so the app follows the operating system again.
Without it, the app stays light and the switch is hidden.
The settings allow-dark-mode and allowDarkMode (logincfg.json) of earlier versions are still supported.

### Adding static assets to the app

Static assets like images, logos, movies, and other files required by your application can be placed in the ```/assets```folder.

The assets are accessible in the running application as ```http(s)://<app url>/assets```

By definition, access to static assets does not require login, so they are always readable / publicly accessible.
Do not place any confidential data in the assets folder.
Always reference assets with absolute URLs, e.g. /assets/images/logo.svg, in markdown (`![logo](/assets/images/logo.svg)`) as well as in code.

When working with version control tools (i.e. git), assets can be maintained along with all other app resources under revision control.

## Tracking User Logins

The platform tracks user logins in the table user within the config database.
The table is written every time a user logs into the system. You can deactivate
this feature by changing the on-login expression.

Alternatively, you may be able to retrieve this information at your identity management platform.
The platform logs user login events in the system log. You can grep the log for messages like this one:

```text
2024-03-20 14:15:32,163 INFO  [com.das.ser.ten.TenantService] (executor-thread-12) Login profile uid=admin email=admin@localhost roles=[admin] username=admin
```

## Restricting Parallel Login Sessions

By default, a user can be logged into an app from any number of browsers and devices at the same time.
To prevent users from sharing their login, you can limit the number of parallel login sessions per user.
To do so, open the entry single-session on the system configuration page (/table/config/dj-config) and set its value
(a setting of type json: any JSON, here an object with a number and a list):

```json
{
  "ID": "single-session",
  "type": "json",
  "json": {
    "maxSessions": 1,
    "exemptRoles": ["webhook"]
  }
}
```

* maxSessions: the maximum number of devices / browsers a user can be logged in on at the same time (default 1)
* exemptRoles: users in any of these roles are not restricted (e.g. technical users that call the API from several systems)

The newest login wins: if a user logs in on another device and thereby exceeds maxSessions,
the oldest session is ended. On the next request, the user is logged out on that device and the login
page shows the message "You signed in on another device. Please sign in again to continue here.".
You can change this text via the key dj.sessionReplaced in the i18n section of
[logincfg.json](i18n.md#customizing-the-cookie-banner-and-login-screen).

The sessions are tracked in the table user within the config database (field sessions).
Only a hash of each session ID is stored, along with the creation time and the browser's user agent.
Users that logged in before the feature was enabled are not affected until they log in again.
The local admin user is never restricted. To turn the feature off, remove the json value from the single-session entry.
