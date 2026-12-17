# Savion junat

Android-aloitusnäytön widget, joka näyttää kaksi seuraavaa lähijunaa Savion asemalta Keravalle ja Helsinkiin sekä kaksi seuraavaa Helsingistä lähtevää K-, R- ja Z-junaa. Jokaisesta lähdöstä näkyy linjatunnus, ennustettu lähtöaika, myöhästyminen tai peruutus ja raide.

Tiedot tulevat Fintrafficin [Digitraffic-rajapinnasta](https://www.digitraffic.fi/rautatieliikenne/) (CC BY 4.0). Sovellus ei tarvitse tunnuksia eikä sijaintilupaa, eikä siinä ole mainoksia. Ainoat käyttöoikeudet ovat verkkoyhteys ja valinnainen tarkkojen hälytysten lupa.

## Widget

Widget on oletuksena 4 × 2 ruudun kokoinen. Ylhäällä ovat Savion lähdöt: vasemmalla Keravalle ja oikealla Helsinkiin. Alla ovat Helsingistä lähtevät K-, R- ja Z-junat, kullakin linjalla oma rivi. Jokainen lähtö on yhdellä rivillä:

```
Saviolta                    Päiv. 10:41  ↻
Keravalle                 │ Helsinkiin
K  10:42  Ajallaan · R3   │ K  10:44  Aikataulu · R4
K  10:52  +3 min · R3     │ K  10:54  Peruttu
─────────────────────────────────────────────
Helsingistä Keravalle
K  10:41  Aikataulu · R1  │ 10:51  Aikataulu · R3
R  10:40  Aikataulu · R6  │ 11:10  Aikataulu · R9
Z  10:45  Aikataulu · R5  │ 11:45  Aikataulu · R11
```

Tilat:

- **Ajallaan**: juna lähtee ennusteen mukaan aikataulussa.
- **+3 min / −1 min**: ennustettu myöhästyminen tai etuajassa lähtö.
- **Aikataulu**: reaaliaikaista ennustetta ei ole, joten aika on aikataulun mukainen.
- **Myöh., ei arviota**: juna on myöhässä, mutta lähtöajasta ei ole arviota.
- **Peruttu**: lähtö on peruttu.
- **Vanha tieto**: viimeisin haku epäonnistui, ja näytetty tieto on edellisestä onnistuneesta hausta.

Savion lähdöissä suunta päätellään junan seuraavista pysähdyksistä, joten tieto pysyy oikeana, vaikka junan pääteasema vaihtuisi. Helsingin lähdöt haetaan Helsinki–Kerava-väliltä. Lähtöasemalla junalla ei yleensä ole ennustetta ennen lähtöä, joten Helsingin lähdöissä näkyy useimmiten Aikataulu.

## Päivitys

Widgetin napautus hakee tiedot heti. Automaattipäivityksen tavoiteväli on noin 15 minuuttia. Jos sovellukselle sallii tarkat hälytykset (Asetukset > Hälytykset ja muistutukset), tavoiteväli on noin 2 minuuttia näytön ollessa päällä ja muulloin 15 minuuttia. Android voi siirtää hälytyksiä, joten tarkkaa päivitysväliä ei voi taata. Sovellus ei herätä laitetta päivittääkseen tietoja.

Jos haku epäonnistuu, widget näyttää viimeisimmän onnistuneen haun tiedot vanhoiksi merkittyinä enintään 30 minuutin ajan. Savion ja Helsingin lähdöt haetaan erikseen, joten toisen haun epäonnistuminen ei vaikuta toiseen.

## Kääntäminen

Tarvitset JDK 17:n ja Android SDK:n, jossa on platform 35 ja build-tools 36. Projektissa on Gradle-wrapper, joten Gradlea ei tarvitse asentaa erikseen.

```
./gradlew :app:assembleDebug
```

Valmis APK on polussa `app/build/outputs/apk/debug/app-debug.apk`. Jos SDK ei ole oletuspaikassa, kerro sen sijainti tiedostossa `local.properties` (`sdk.dir=/polku/sdk`) tai ympäristömuuttujassa `ANDROID_HOME`.

Android Studiossa valitse File > Open ja projektikansio. Käännä APK valikosta Build > Generate App Bundles or APKs > Generate APKs (valikon nimi voi olla myös Build APK(s)).

### GitHub Actions

Työnkulku `Build Android APK` kääntää debug- ja release-APK:n jokaisesta pushista `main`- tai `master`-haaraan, ja sen voi käynnistää myös käsin (Actions > Build Android APK > Run workflow). APK:t löytyvät ajon Artifacts-kohdasta nimillä `savion-junat-debug.apk` ja `savion-junat-release.apk`, eikä niitä tarvitse purkaa.

Release-APK allekirjoitetaan repositorion salaisuuksilla `KEYSTORE_BASE64` (avaintiedosto base64-muodossa), `KEYSTORE_PASSWORD`, `KEY_ALIAS` ja `KEY_PASSWORD`. Jos jokin niistä puuttuu, tuloksena on allekirjoittamaton `savion-junat-release-unsigned.apk`, jota ei voi asentaa.

Debug-APK:n allekirjoitus vaihtuu, jos APK käännetään eri ympäristössä. Silloin vanha sovellus pitää poistaa ennen päivitystä.

## Asentaminen

1. Siirrä APK puhelimeen ja avaa se. Salli asennus kyseisestä lähteestä, jos Android pyytää. Luvan voi poistaa asennuksen jälkeen.
2. Avaa Savion junat ja valitse **Lisää widget aloitusnäyttöön**.

Päivityksen jälkeen aloitusnäytöllä oleva widget säilyttää aiemman kokonsa. Kokoa voi muuttaa painamalla widgettiä pitkään ja vetämällä reunasta.
