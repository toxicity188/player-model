# #0005 BetterModel builds its pack after PlayerModelTest.onEnable. Merge at first pack request and inspect current BetterModel overlays.

- 2026-12-14T12:59:33Z `issue`: BetterModel builds its pack after PlayerModelTest.onEnable. Merge at first pack request and inspect current BetterModel overlays.
- 2026-12-14T13:03:05Z `attempt`: First pack request merges BetterModel assets after server startup. Reference uses identical loopback asymmetric skin with ModelProfileSkin. (worked)
- 2026-12-14T13:03:10Z `fix`: Reference ref1.png shows both PlayerModel displays and BetterModel steve DummyTracker with matching asymmetry. MCTest load confirmed 2309b6ca187fccf2ca10c15c2013f830927b7d22.
