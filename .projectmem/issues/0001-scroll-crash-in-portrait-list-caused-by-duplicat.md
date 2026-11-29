# #0001 Scroll crash in portrait list caused by duplicate keys or recycled bitmaps during rapid LazyColumn recycling

- 2026-11-29T10:16:15Z `issue`: Scroll crash in portrait list caused by duplicate keys or recycled bitmaps during rapid LazyColumn recycling [app/src/main/java/com/aashik/music/ui/AlbumArtImage.kt:113]
- 2026-11-29T10:16:22Z `attempt`: Added !isRecycled and try-catch around asImageBitmap() and appended index to LazyColumn item keys to guarantee uniqueness [app/src/main/java/com/aashik/music/ui/AlbumArtImage.kt:113] (worked)
- 2026-11-29T10:16:23Z `fix`: Guarded bitmap against isRecycled and asImageBitmap() failure, indexed keys in MobileMusicScreen and MobileSearchScreen [app/src/main/java/com/aashik/music/ui/AlbumArtImage.kt:113]
