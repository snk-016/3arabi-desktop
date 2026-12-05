# 3arabi Desktop

Independent JVM extensions for [CloudStream Desktop 1.0.0](https://github.com/snk-016/cloudstream-desktop/releases/tag/v1.0.0) on Windows and Linux. The extensions are Desktop adaptations of [Abodabodd/re-3arabi](https://github.com/Abodabodd/re-3arabi), maintained by [snk-016](https://github.com/snk-016).

## Install

1. In CloudStream Desktop, open **Extensions** and select **Add Repository**.
2. Paste this address and select **Add Repository**.

   ```text
   https://raw.githubusercontent.com/snk-016/3arabi-desktop/main/repo.json
   ```

3. Install the extensions you want from **Available**. Each release package has a SHA-256 digest for the app to verify.

The first public releases are version 1. Their extension IDs, JVM namespaces, and provider names are independent from the original packages. Providers appear with a **(3arabi Desktop)** suffix in the app.

## Available extensions

| | | |
| --- | --- | --- |
| 3isk | Aflaam | Asia2TV 2 |
| Akwam | AlooyTV | Anime3rb |
| Brstej | Carateen | DimaToon |
| Eshek | Krmzy | LodyNet |
| ShahidWBas | TopCinema | TukTukcima |
| TuniflexBlog | TVgarden (Famelack) | |

Catalog coverage, artwork, playback, and downloads vary by source. These packages were checked for JVM loading and checksum verification. Playback availability depends on the service and the selected player. The initial catalog omits YouTube, whose account settings in Desktop 1.0.0 depend on the earlier package identity, and AnimeRCO, whose embedded helper needs a separate review.

## Build and verify

See [BUILDING.md](BUILDING.md) for the pinned Desktop SDK, dependency locks and reproducible provider builds. [Provider packages](https://github.com/snk-016/3arabi-desktop/releases/tag/providers-v1) and [SHA-256 checksums](SHA256SUMS) are available for the first release.

## Credits and permissions

Original provider code and project by **Abdullah (Abodabodd)** and the contributors to **re-3arabi**. Desktop adaptations and public packaging by **snk-016**. See [credits and third-party notices](NOTICES.md) and the [original contributor history](https://github.com/Abodabodd/re-3arabi/graphs/contributors).
