# Leaving Soon (1.0.5 candidate)

The optional Home row shows movies and series belonging to one Jellyfin tag or collection. It uses the same posters, detail pages and remote navigation as other Home rows. Existing poster overlays remain intact.

In **Settings → Customization → Home → Leaving Soon**, choose **Choose rotation list**. Select **Jellyfin tag** or **Jellyfin collection**, choose the exact rotation source, review its visible movie/series count, then select **Use this list**. This enables the row at the bottom of Home. The choice and visibility toggle are saved locally for the current Jellyfin server/account; other clients' Home sections are unchanged.

Common sources such as `rotate`, `JE Arr Tag: rotate`, `Leaving Soon` and `Last Chance` are listed first, but no source is selected automatically. Watched titles are included. Jellyfin continues to enforce the account's library permissions. Lists load in pages of 40. The row refreshes when returning to Home, on library changes and every five minutes while Home is visible. Empty/unavailable lists stay hidden and can return on a later successful refresh.

## Where membership comes from

An overlay is part of the poster image. It does not by itself give the client a searchable rotation list or deletion deadline. A tag in Radarr/Sonarr also needs to be exposed in Jellyfin before this row can query it.

- **Tag route:** Jellyfin Enhanced can copy Arr tags into Jellyfin Movie/Series metadata through its Tags Sync task. The documented default prefix is `JE Arr Tag: `, producing `JE Arr Tag: rotate`. Use the actual tag shown by the picker; prefixes/configuration may differ. Existing server-side sync must also remove obsolete tags so the list stays accurate.
- **Collection route:** Current Maintainerr supports media-server collections. An appropriate rotation rule group can expose its managed collection in Jellyfin unless configured to stay in Maintainerr only. Use the exact collection containing titles scheduled for rotation, rather than a general collection.

Both routes depend on the versions and configuration installed on the server. If neither source is present, the row is implemented but cannot identify the overlaid titles yet. The source picker provides a read-only check from the signed-in TV account. This feature does not configure the plugins, run sync/deletion tasks, read Arr/Maintainerr APIs, or infer removal dates. It does not need an Arr or Maintainerr API key on the TV.

References: [Jellyfin Enhanced tag sync](https://n00bcodr.github.io/Jellyfin-Enhanced/12.16/arr/arr-settings/#tag-synchronization), [Maintainerr collections](https://docs.maintainerr.info/collections/).

## Hardware checks still required

Verify source discovery/counts on the actual server, opening both a movie and a series from the row, returning to Home, scrolling beyond 40 entries if available, and hiding/showing the row. An initially empty rotation source should appear when it later receives members. Confirm posters retain their existing overlays. No real media request or deletion is needed.
