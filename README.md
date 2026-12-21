<p align="center">
  <a href="https://dashjoin.com">
    <picture>
      <source media="(prefers-color-scheme: dark)" srcset=".github/assets/dashjoin-logo-reverse.svg">
      <img src=".github/assets/dashjoin-logo.svg" alt="Dashjoin" height="64">
    </picture>
  </a>
</p>

<h3 align="center">Build the software you need, fast. Even faster with AI, verifiable either way.</h3>

<p align="center">Verifiable agentic engineering on an open ontology.</p>

<p align="center">
  <a href="https://github.com/dashjoin/platform/actions"><img src="https://github.com/dashjoin/platform/workflows/Dashjoin%20CI%20build/badge.svg" alt="CI build"></a>
  <a href="https://github.com/dashjoin/platform/tree/master/dashjoin-core/src/test/java/org/dashjoin/service"><img src="https://img.shields.io/badge/junit_coverage-84%25-brightgreen" alt="JUnit coverage"></a>
  <a href="https://github.com/dashjoin/platform/stargazers"><img src="https://img.shields.io/github/stars/dashjoin/platform" alt="GitHub stars"></a>
  <a href="https://github.com/dashjoin/platform/issues"><img src="https://img.shields.io/github/issues/dashjoin/platform" alt="GitHub issues"></a>
  <img src="https://img.shields.io/github/commit-activity/m/dashjoin/platform" alt="Commit activity">
  <a href="https://github.com/dashjoin/platform/blob/master/LICENSE"><img src="https://img.shields.io/github/license/dashjoin/platform" alt="License"></a>
</p>

<p align="center">
  <a href="https://dashjoin.com/"><img src=".github/assets/demo.gif" alt="Claude Code with the Dashjoin Agent Skills connects Kubernetes, an Excel sheet, Office 365 and Jira, builds an app on them, and the whole app is about 700 lines of readable files" width="900"></a>
  <br>
  <sub>Claude Code with the Dashjoin Agent Skills builds an app on four sources, and the result is about 700 lines you can read. <a href="https://dashjoin.com/">Watch the 80-second video</a></sub>
</p>

Dashjoin is the open-source platform for verifiable agentic engineering. It connects your existing databases into an open ontology, so AI understands your business data. With Dashjoin Agent Skills, AI assistants build apps on top of it with a fraction of the code: only the essential logic, small enough to verify for security and GDPR. Build with AI, in visual editors, or both. Self-host for free or run in our EU cloud.

```bash
docker run -p 8080:8080 -e DJ_ADMIN_PASS=djdjdj dashjoin/platform
```

Then open http://localhost:8080 and log in as `admin` with the password you set.

[Dashjoin Agent Skills](https://github.com/dashjoin/agent-skills) · [Docker Compose with AI](https://github.com/dashjoin/docker-compose) · [Playground](https://playground.dashjoin.com/) · [Documentation](https://dashjoin.github.io/platform)

## Understand: an open ontology of your data

AI understands your business data across all sources, without migration.

<table>
  <tr>
    <td valign="top" width="33%">
      <b>Your existing databases</b><br><br>
      Connect SQL and NoSQL databases, then browse, search and edit their contents. Extend the schema on the fly.
    </td>
    <td valign="top" width="33%">
      <b>Linked across sources</b><br><br>
      Define relationships between databases, so records link to each other wherever they are stored.
    </td>
    <td valign="top" width="33%">
      <b>Federate or load</b><br><br>
      Map external sources to your model. Query them where they live, or load them into a warehouse.
    </td>
  </tr>
  <tr>
    <td valign="top" width="33%">
      <a href="https://www.youtube.com/watch?v=zXXtR9zSOXs"><img src="https://img.youtube.com/vi/zXXtR9zSOXs/mqdefault.jpg" alt="Video: Dashjoin as a database frontend"></a>
    </td>
    <td valign="top" width="33%">
      <a href="https://www.youtube.com/watch?v=_itCZjvw9D8"><img src="https://img.youtube.com/vi/_itCZjvw9D8/mqdefault.jpg" alt="Video: databases and relationships"></a>
    </td>
    <td valign="top" width="33%">
      <a href="https://www.youtube.com/watch?v=ZsjyucALidY"><img src="https://img.youtube.com/vi/ZsjyucALidY/mqdefault.jpg" alt="Video: data integration and federation"></a>
    </td>
  </tr>
</table>

## Build: with AI, in visual editors, or both

AI builds the app, and you can still read every line. Dashjoin Agent Skills teach AI coding assistants to build Dashjoin apps. The result is only the essential logic: queries, rules and integrations. People create and change the same files in the visual editors.

<table>
  <tr>
    <td valign="top" width="33%">
      <b>AI in your app</b><br><br>
      Use large language models, image classification, translation and entity reconciliation in your app.
    </td>
    <td valign="top" width="33%">
      <b>Query catalog and editor</b><br><br>
      Dashjoin collects schema information into a catalog that powers a graphical query editor.
    </td>
    <td valign="top" width="33%">
      <b>Layout designer</b><br><br>
      Design the pages for each type in your data, with charts from the query editor.
    </td>
  </tr>
  <tr>
    <td valign="top" width="33%">
      <a href="https://www.youtube.com/watch?v=m5ysD2AlbcE"><img src="https://img.youtube.com/vi/m5ysD2AlbcE/mqdefault.jpg" alt="Video: AI in Dashjoin apps"></a>
    </td>
    <td valign="top" width="33%">
      <a href="https://www.youtube.com/watch?v=yxjE8GgXtfo"><img src="https://img.youtube.com/vi/yxjE8GgXtfo/mqdefault.jpg" alt="Video: query catalog and editor"></a>
    </td>
    <td valign="top" width="33%">
      <a href="https://www.youtube.com/watch?v=RuM-im9wd58"><img src="https://img.youtube.com/vi/RuM-im9wd58/mqdefault.jpg" alt="Video: layout designer"></a>
    </td>
  </tr>
</table>

## Verify: trust you can check

You can prove the app is secure and GDPR-compliant. Access control is enforced by the platform, the code is open source, and every change goes through a release process.

<table>
  <tr>
    <td valign="top" width="33%">
      <b>Functions and processes</b><br><br>
      Call REST services from your app and monitor their progress.
    </td>
    <td valign="top" width="33%">
      <b>Collaboration and release process</b><br><br>
      Develop apps as a team in Dashjoin Studio and release them through git.
    </td>
    <td valign="top" width="33%">
      <b>Self-host or EU cloud</b><br><br>
      Run the open-source platform yourself, or book a managed tenant in our EU cloud.
    </td>
  </tr>
  <tr>
    <td valign="top" width="33%">
      <a href="https://www.youtube.com/watch?v=XuymQh6aMIk"><img src="https://img.youtube.com/vi/XuymQh6aMIk/mqdefault.jpg" alt="Video: functions and processes"></a>
    </td>
    <td valign="top" width="33%">
      <a href="https://www.youtube.com/watch?v=Nf3OlChn7p0"><img src="https://img.youtube.com/vi/Nf3OlChn7p0/mqdefault.jpg" alt="Video: collaboration and release process"></a>
    </td>
    <td valign="top" width="33%"></td>
  </tr>
</table>

## Get started

- **Docker:** `docker run -p 8080:8080 -e DJ_ADMIN_PASS=djdjdj dashjoin/platform`
- **[Docker Compose](https://github.com/dashjoin/docker-compose):** the platform with an AI backend, an MCP proxy and PostgreSQL. The AI can run on local models.
- **[Dashjoin Agent Skills](https://github.com/dashjoin/agent-skills):** let Claude Code, Codex, Cursor or Gemini CLI build your app.
- **[Playground](https://playground.dashjoin.com/):** try Dashjoin in the browser, no install.
- **[Download](https://download.dashjoin.com/)**
- **[Managed tenant in our EU cloud](https://dashjoin.com/#getstarted):** platform plus PostgreSQL, run by us.

## Learn

- [Documentation](https://dashjoin.github.io/platform)
- [Live demo app](https://github.com/dashjoin/djapp-music)
- [Video tutorials](https://www.youtube.com/@dashjoin)
- [Blog](https://medium.com/@dashjoin)
- [Training course (PDF)](https://download.dashjoin.com/training/platform.pdf)

## Contribute

Contributions are welcome.

- [Join our Slack](https://join.slack.com/t/dashjoin/shared_invite/zt-1274qbzq9-mwxBq4WwSTJsITjrvYV4pA) and say hello.
- [Open an issue](https://github.com/dashjoin/platform/issues) with the `enhancement` label to suggest an idea.
- [Fix a good first issue](https://github.com/dashjoin/platform/issues?q=is%3Aissue+is%3Aopen+label%3A%22good+first+issue%22).
- Follow us on [LinkedIn](https://www.linkedin.com/company/85053601), [YouTube](https://www.youtube.com/@dashjoin), [Mastodon](https://fosstodon.org/@dashjoin) or [Bluesky](https://bsky.app/profile/dashjoin.bsky.social).
