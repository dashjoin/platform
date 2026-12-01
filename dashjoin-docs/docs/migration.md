# Migrating to 8.0

Dashjoin 8.0 comes with a new user interface. It renders the existing pages, table and record layouts, and widgets,
so apps built for earlier versions keep working without changes in most cases.
This section lists what changed, what is translated automatically, and what needs your attention.

The documentation of earlier versions is available via the version selector at the top of this page.

## What Keeps Working

The following formats of earlier versions are still read. New layouts should use the format in the right column.
The [Lint page](user-interface.md#app) reports options that are no longer read.

Earlier versions | 8.0
---|---
URLs like /#/page/Info, /#/table/db/table, /#/resource/db/table/pk, /db/table, /db/table/pk | /page/Info, /table/db/table, /resource/db/table/pk (old links and bookmarks are forwarded)
/#/full/Pagename | the page's frame setting (toolbar, sidebar: false)
size: 8 | class: md:col-span-8
fxHide: lt-md | class: hidden md:block
style: {"height": "100%"} (kebab-case CSS) | class: h-full, or style in camelCase
style: {"scales.y.min": 0} (chart options) | chartOptions: {"scales": {"y": {"min": 0}}}
card widget | "card": true on a container (or any widget)
actionTable widget, properties | table widget, actions
datagrid widget | table widget with editable: true and onChange / onCreate / onDelete
display icons | schema with icon per key
table hideColumns, filters | schema with hidden / filter per column
button print | onClick
mdxeditor expression / properties | actions
form field choices, choicesUrl, jsonata, displayWith, widget password | options, ref, writeOnly
$dialog inputs, type: submit, options.alert | schema, submit: true, alert
$progress variant, linear | value, max
$setActiveStep, $stepForward, $stepBack | $setVariable('step', ...)
pk1, {database, table, pk1} | pk (an array of the key values), {database, table, pk}
sidenav-width-px setting | --sidebar-width in assets/theme.css
allow-dark-mode setting, allowDarkMode in logincfg.json | color-scheme: light dark in assets/theme.css
logincfg.json keys signInTabText, icon, backgroundImage, primaryColor, providers, ... | a login page layout in logincfg.json
a dj-toolbar without language, dark mode, user, and logout | these controls are added automatically

See the [widget reference](widget-reference.md) and [Administration](administration.md) for the details of the new formats.

## What Needs Your Attention

### JavaScript Expressions

Expressions starting with "// JavaScript" are no longer supported, since evaluating code stored in layouts is a security risk.
Rewrite them in JSONata, or move the logic into a [React widget](development-production.md#developing-a-custom-widget).

### Theme

The settings theme, dark-theme, and base-theme (Material UI theme options) are no longer read.
Colors, fonts, and component styles are defined in the app's assets/theme.css file instead
(see [Theme](administration.md#theme)). The default style applies until you add this file.

### Custom Widgets and Custom UI Builds

In earlier versions, custom widgets were added to the UI source code, which was then built and deployed to the app's assets/public_html folder.
In 8.0, widgets are written in TSX and stored in config/widget. They are compiled in the browser, so no build is required
(see [Developing a Custom Widget](development-production.md#developing-a-custom-widget)).
Port your widgets to this format. A UI in the assets/public_html folder is no longer served.

### Web Assets

The platform's default assets (logincfg.json, theme.css, favicon.ico, the PWA manifest) are overridden by a file of the same name
in the app's assets folder, or in an instance's folder set with DASHJOIN_WEBROOT
(see [Serving Different Web Assets per App Instance](development-production.md#serving-different-web-assets-per-app-instance)).
The assets/public_html folder is no longer read by default: if your app keeps files there, move them into the assets folder,
or set DASHJOIN_WEBROOT to assets/public_html.

The same applies to changes to the login page or the cookie banner: these are now layouts in assets/logincfg.json
(see [The Login Page](administration.md#the-login-page) and [I18N](i18n.md#customizing-the-cookie-banner-and-login-screen)).
The login page texts of earlier versions (i18n keys like newUser or createAccount) are no longer used.

### OpenID

The OpenID login now ends in a session of the platform. Register the redirect URL https://your-app/auth-callback with your identity provider
(see [Configuring OpenID](administration.md#configuring-openid)). The fields redirectUri and postLogoutRedirectUri are ignored.

### Sessions and Calls to the REST API

The browser session is kept in HttpOnly cookies. HTML widgets that call the platform's REST API themselves must send the header
`X-CSRF-Token: localStorage.getItem('dj-csrf-token')`. API clients outside the browser keep using Basic or Bearer authentication.

### Forms

Forms are defined by a JSON schema (see [Form Widgets](widget-reference.md#form-widgets)).
Conditional fields using "if" or the switch / case keywords are no longer supported. Use oneOf instead (see the [FAQ](faq.md)).
Saving a record is no longer undoable for a few seconds (the edit widget's mutationMode); changes are saved right away.

### Widgets That Are No Longer Supported

* activity-status is ignored
* input, layout-switch, and spreadsheet are no longer supported. Use a form schema, the layout-edit-switch widget, and a React widget respectively

### Not Available Yet

The following features of earlier versions are not available in 8.0 yet:

* loading assets/extensions/main.js (see [Adding Custom JavaScript](development-production.md#adding-custom-javascript))
* autoLogin in logincfg.json
* downloading a file from an expression, and scrolling to a widget via $navigate({id})
