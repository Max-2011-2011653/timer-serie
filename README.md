# Timer Serie

Timer vocale per serie e riposo per **Samsung Galaxy Watch** (Wear OS, app standalone).
Annunci vocali (preparati, serie N, riposo, ultima, fine), conto alla rovescia,
vibrazione e controllo della frequenza cardiaca (FC min / FC max).

## Novità 2.1.0: audio più forte

- Voce sul canale **sveglia** (`USAGE_ALARM`) invece di "media": sull'orologio è molto più alto.
- Volume sveglia portato al massimo durante l'allenamento e **ripristinato** allo stop.
- Amplificatore `LoudnessEnhancer` regolabile dall'app con **Potenza voce** (0-12 dB, predefinito 6).
  Se senti distorsione abbassalo; se serve più volume alzalo.
- Clip vocali riprocessate (filtro sui bassi, enfasi sulle medie, compressione, limitatore).
  Gli originali sono in `audio-originali/`; per rigenerarle: `./tools/boost_audio.sh` (serve ffmpeg).

## Compilare l'APK

**Su GitHub (senza installare nulla):** dopo il push, scheda *Actions* → *Build APK* →
apri l'ultima esecuzione → in fondo, artefatto **TimerSerie-apk** → scarica e decomprimi.

**In locale:** apri la cartella con Android Studio e usa *Build > Build APK(s)*,
oppure `gradle assembleDebug` (Gradle 8.10+, JDK 17).
L'APK è in `app/build/outputs/apk/debug/app-debug.apk`.

## Installare sul Galaxy Watch (ADB via Wi-Fi)

1. Sull'orologio: Impostazioni > Info orologio > Software > tocca 7 volte *Versione software*.
2. Impostazioni > Opzioni sviluppatore > attiva *Debug ADB* e *Debug tramite Wi-Fi*.
3. Dal computer:

```bash
adb connect INDIRIZZO_IP:PORTA     # quello mostrato sull'orologio
adb install -r app-debug.apk
```

Al primo avvio concedi il permesso per i sensori (frequenza cardiaca).
