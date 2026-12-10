# Leaving Soon (1.0.5 candidate)

The Home row shows movies and series from Jellyfin Enhanced's removal queue, or from one Jellyfin tag or collection. It is enabled by default with the Enhanced source for accounts without a saved choice. Existing explicit Off or custom source selections are preserved. It uses the same posters, detail pages and remote navigation as other Home rows. Existing poster overlays remain intact.

No TV setup is needed when the server's Enhanced queue is configured and the account has no previous override. The row appears directly after **Continue Watching**, or after **My Media** when Continue Watching is empty/absent. Without either anchor it appears before the regular content rows, after existing special notices/Now Playing. Empty/unavailable queues stay hidden.

To change or disable it, open **Settings → Customization → Home → Leaving Soon**. **Choose rotation list** allows **Jellyfin Enhanced — Leaving Soon**, **Jellyfin tag**, or **Jellyfin collection**. Review the visible movie/series count, then select **Use this list**. The choice and visibility toggle are saved locally for the current Jellyfin server/account; other clients' Home sections are unchanged.

Common sources such as `rotate`, `JE Arr Tag: rotate`, `Leaving Soon` and `Last Chance` are listed first, but no source is selected automatically. Watched titles are included. Jellyfin continues to enforce the account's library permissions. Lists load in pages of 40. The row refreshes when returning to Home, on library changes and every five minutes while Home is visible. Empty/unavailable lists stay hidden and can return on a later successful refresh.

If the server-wide tag filter is empty, discovery also checks the signed-in user's movie/show libraries individually. A failed library lookup is reported as an error rather than silently presented as an empty/complete tag list. This compatibility fallback does not create or synchronize tags.

## Where membership comes from

An overlay is part of the poster image. It does not by itself give the client a searchable rotation list or deletion deadline. A tag in Radarr/Sonarr also needs to be exposed in Jellyfin before this row can query it.

- **Enhanced queue route (preferred):** Compatible Jellyfin Enhanced versions provide `GET /JellyfinEnhanced/leaving-soon/items` for signed-in users, filtered to their accessible titles. Configure Maintainerr in that plugin's server settings. The fork only reads this fixed Jellyfin route; it does not read plugin/admin configuration, call removal-action endpoints, or handle service keys. Soonest-first order is preserved. Up to 500 titles are read into an account-bound in-memory snapshot and displayed in pages of 40; larger or malformed responses fail rather than silently presenting a complete truncated queue. Stream/source fields are excluded before SDK decoding because Home does not need them and newer plugin stream enums may exceed this fork's SDK version. This projection does not affect playback negotiation.

- **Tag route:** Jellyfin Enhanced can copy Arr tags into Jellyfin Movie/Series metadata through its Tags Sync task. The documented default prefix is `JE Arr Tag: `, producing `JE Arr Tag: rotate`. Use the actual tag shown by the picker; prefixes/configuration may differ. Existing server-side sync must also remove obsolete tags so the list stays accurate.
- **Collection route:** Current Maintainerr supports media-server collections. An appropriate rotation rule group can expose its managed collection in Jellyfin unless configured to stay in Maintainerr only. Use the exact collection containing titles scheduled for rotation, rather than a general collection.

These routes depend on the versions and configuration installed on the server. If no source is present, the row is implemented but cannot identify the overlaid titles yet. The source picker provides a read-only check from the signed-in TV account. This feature does not configure the plugins, run sync/deletion tasks, read Arr/Maintainerr APIs, or infer removal dates. It does not need an Arr or Maintainerr API key on the TV.

User setup: the supplied recording shows Jellyfin Enhanced **12.18.0.0** with *arr panels gated by `Needs *arr service`. Configure the Sonarr/Radarr connections in Jellyfin Enhanced using their respective URLs/keys, save and reload, then configure the Maintainerr card with Maintainerr's own URL/key. Leave Tags Sync off for the queue route. These are user-side plugin connection settings; do not change Maintainerr rules, deletion actions or retention periods. An Arr `rotate` tag may mean eligibility rather than current queue membership, so tag sync alone is not a substitute for the actual removal queue.

To distinguish missing metadata from discovery problems, read one overlaid title's **Edit metadata → Tags** in Jellyfin web/desktop without saving. Ordinary subject/keyword tags do not identify a rotation queue. If that title has no rotation tag, check whether the installed Jellyfin Enhanced exposes **\*arr → Tags Sync** before following setup steps for a different plugin version. Review existing sync filters and prefix/cleanup settings before changing them: narrowing a filter with prefixed-tag cleanup enabled can remove other previously synchronized tags. Never manually apply a permanent `rotate` tag as a substitute for a maintained queue.

References: [Jellyfin Enhanced queue API](https://n00bcodr.github.io/Jellyfin-Enhanced/12.17/advanced/api/), [Maintainerr settings](https://n00bcodr.github.io/Jellyfin-Enhanced/12.17/enhanced/tags-status/#leaving-soon-maintainerr-or-reclaimerr), [tag sync](https://n00bcodr.github.io/Jellyfin-Enhanced/12.16/arr/arr-settings/#tag-synchronization), [Maintainerr collections](https://docs.maintainerr.info/collections/).

## Hardware checks still required

Verify source discovery/counts on the actual server, opening both a movie and a series from the row, returning to Home, scrolling beyond 40 entries if available, and hiding/showing the row. An initially empty rotation source should appear when it later receives members. Confirm posters retain their existing overlays. No real media request or deletion is needed.
