# Galerie 2.0

Galerie fotek a videí pro Android 11 a novější. Napsaná v Kotlinu a Jetpack Compose s designem Material You.

## Co umí

- **Fotky:** všechny fotky a videa v mřížce, seskupené podle dne (při 5 a více sloupcích podle měsíce).
- **Počet sloupců:** mění se roztažením nebo stažením dvěma prsty (2 až 7).
- **Plynulé označování:** podrž fotku a táhni prstem. Označí se celý rozsah a u okraje obrazovky se mřížka sama posouvá. Když začneš na už označené fotce, rozsah se naopak odznačí. Celý den označíš kroužkem u nadpisu.
- **Hromadné akce:** sdílet, přidat do oblíbených, přesunout do alba (i do nového), poslat do koše.
- **Alba:** vyhledávání, rychlé karty Oblíbené, Videa a Koš.
- **Prohlížeč:** listování do stran, zoom dvěma prsty (až 6×), přiblížení poklepáním, celoobrazovkový režim klepnutím, prezentace, informace o souboru, Nastavit jako…, Otevřít v…
- **Editor:** 11 filtrů; jas, kontrast, sytost, teplota a světla; ořez s poměry stran (1:1, 4:3, 16:9…), otočení a zrcadlení. Ukládá se jako kopie do *Obrázky/Galerie* a originál zůstane netknutý.
- **Koš:** obnovení, trvalé smazání a vysypání koše (Android maže položky v koši sám po 30 dnech).
- **Nastavení:** světlý, tmavý nebo systémový motiv, barvy podle tapety, počet sloupců, seskupování, skrytí videí, délka snímku v prezentaci a volitelné mazání bez potvrzovacích dialogů.

## Jak z toho dostat APK

### Možnost 1: GitHub (bez instalace čehokoli)
1. Na github.com si založ nový repozitář (může být soukromý).
2. Nahraj do něj **obsah** této složky (Add file → Upload files, přetáhni všechny soubory a složky včetně `.github`).
3. Otevři záložku **Actions**. Sestavení „Sestavit APK“ se spustí samo a trvá zhruba 5 minut.
4. Po dokončení klikni na běh a dole v části **Artifacts** stáhni `Galerie`. V zipu je `Galerie.apk`.
5. Pošli APK do telefonu a nainstaluj ho (Android se zeptá na povolení instalace z neznámého zdroje).

### Možnost 2: Android Studio
Otevři tuto složku v Android Studiu, počkej na synchronizaci a zvol *Build → Build App Bundle(s) / APK(s) → Build APK(s)*.

## Poznámky
- Aplikace má vlastní ID (`cz.galerie.app`), takže se nainstaluje vedle tvé staré verze a nic nepřepíše.
- Každé sestavení je podepsané stejným klíčem (`app/galerie.keystore`), takže další verze jdou instalovat rovnou přes předchozí.
- Oblíbené se ukládají jen v aplikaci. Mazání a přesouvání jdou přes systém, takže se Android zeptá na potvrzení. To se dá v Nastavení vypnout.
