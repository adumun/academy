# Academic Labs integration — ADU-285

Academy owns discovery and launch pages. Academic Labs owns the published catalogue and executable activities. Integrate navigation, not the execution origin: /labs/, /labs/explore/?q=...&topic=...&course=..., /labs/activities/<slug>/ are Academy pages; the launch link targets the unchanged https://academic-labs.adumun.cl/activities/<slug>/. No iframe, proxy, DNS changes, redirects, copying executable assets, learner identity, or submission ingestion.

The catalogue is a pinned metadata snapshot of adumun/academic-labs master commit a5821739b9178b0b8c6e83ddc7c3ca9711d7df6e (schema 2, 37 published activities, 11 topics, 2 courses). source.json records the exact blob. Updating requires obtaining the new exact catalogue at a reviewed commit, updating snapshot and source metadata together, validating the schema and tests, then following the Academy preview/release workflow. There is deliberately no runtime cross-origin fetch or automatic publication. Do not edit the snapshot by hand.

Historic URLs, asset paths, query strings, exports and runtime remain with Academic Labs. The two hybrid Kafka activities retain their documented legacy dependencies. TXT is self-reported local evidence, not proof of identity, mastery or certification. No redirect of legacy URLs is necessary for this launch model.

Verification: existing portal gates, snapshot integrity, all generated detail routes and external launch targets; browser smoke on compiled Academy, four viewports and two themes. A separate live smoke of actual external activity execution and download, Cloudflare commit and hosted preview, and full accessibility review remain required for ticket completion. Rollback: revert Academy integration via PR; original Labs is unaffected. No changes to labs.adumun.cl.

Sources: https://github.com/adumun/academic-labs/blob/a5821739b9178b0b8c6e83ddc7c3ca9711d7df6e/README.md ; https://github.com/adumun/academic-labs/blob/a5821739b9178b0b8c6e83ddc7c3ca9711d7df6e/catalog.json ; https://adumun.atlassian.net/browse/ADU-285 .
