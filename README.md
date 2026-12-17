# Liettuan harjoittelu

Suomenkielinen liettuan kielen harjoittelusovellus aloittelijalle. Sovellus toimii yhtenä staattisena sivuna (`index.html`) ilman palvelinta tai kirjautumista, esimerkiksi GitHub Pagesissa. Samasta sovelluksesta on myös Android APK.

## Android APK

Lataa uusin APK [Releases-sivulta](https://github.com/user716253/liettuan-harjoittelu/releases) ja asenna se Android-puhelimeen. Android kysyy ensimmäisellä kerralla lupaa asentaa sovellus selaimesta tai tiedostonhallinnasta.

APK sisältää koko sovelluksen ja toimii myös offline. Sovellus tarkistaa käynnistyessään GitHubista, onko uusi versio julkaistu, ja tarjoaa päivityksen yhdellä napautuksella (Android vahvistaa asennuksen vielä erikseen). Eteneminen säilyy päivityksessä. Ääni käyttää puhelimen omaa puhesynteesiä ja ääntämistehtävät puhelimen puheentunnistusta (mikrofonilupa kysytään tarvittaessa). Eteneminen tallentuu sovellukseen puhelimessa.

APK:n voi rakentaa itse komennolla `./android/build-apk.sh` (vaatii JDK:n ja Android SDK:n). Ilman omaa allekirjoitusavainta käytetään debug-avainta.

## Ominaisuudet

- 25 yksikköä, 100 oppituntia ja 603 ilmausta
- Oppimispolku, kielioppioppaat ja "Miksi näin?" -selitykset
- Yksikkökoe jokaisen yksikön lopussa arvosanoineen
- Päivän haaste, päivän tehtävät, päivän sana ja kausioppitunti
- Tarinat, roolileikit ja kuuntelukeskustelut
- Tänään kerrattavat -älykertaus, Vaikeat sanat, Erota samankaltaiset, Täydennä lause ja Tasapainoinen harjoitus
- Osaamiskartta ja perusteltu seuraavan harjoituksen suositus
- Sanakirjahaku, oma sanasto, suosikit ja CSV-lataus
- Arkielämän tilannepaketit, käytännön kuuntelu ja äännetreeni
- Kuuntelu- ja puhumistehtävien ohitus ilman rangaistusta
- Mestaruusmitalit, saavutukset, XP-kauppa, tasot ja liiga
- Todistukset suoritetuista yksiköistä
- Kesken jääneen harjoituksen jatkaminen

## Etenemisen tallennus

Eteneminen tallentuu käyttäjän omaan laitteeseen (`localStorage`), joten se säilyy samalla laitteella ja selaimella tai APK:ssa. Asetuksista etenemisen voi viedä ja tuoda tiedostona tai siirtokoodina toiselle laitteelle.

## Käyttö selaimessa

Avaa julkaistu sivu selaimessa tai avaa `index.html` paikallisesti. Ääni käyttää selaimen puhesynteesiä ja mikrofonitunnistus selaimen puheentunnistusta, jos ne ovat käytettävissä.
