# hhj
Android M3U player for HLS, DASH MPD, and ClearKey DRM streams
# M3U Player

Riproduttore Android basato su Kotlin e AndroidX Media3 per playlist M3U contenenti:

- HLS (`.m3u8`)
- DASH (`.mpd`)
- HLS/DASH con protezione ClearKey
- playlist locali e playlist remote HTTP(S)

## Supporto ClearKey

Il formato consigliato è:

```m3u
#KODIPROP:inputstream.adaptive.license_type=clearkey
#KODIPROP:inputstream.adaptive.license_key=KID:KEY
https://example.com/manifest.mpd
```

Sono accettati anche:

```m3u
#KODIPROP:inputstream.adaptive.license_key=https://license.example/key
#KODIPROP:inputstream.adaptive.license_key=KID|KEY
```

Il KID e la KEY possono essere esadecimali (anche con prefisso `0x`) oppure Base64/Base64URL.

Per playlist HLS si possono usare attributi EXT-X-KEY:

```m3u
#EXT-X-KEY:METHOD=CLEARKEY,KEYID="KID",URI="KID:KEY"
```

## Build

Aprire il repository in Android Studio, sincronizzare Gradle e eseguire il modulo `app` su Android 7.0+.
