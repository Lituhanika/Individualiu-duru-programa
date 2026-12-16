# Durų braižytojo darbo vieta (Java)

Atskira darbalaukio programa braižytojui, rengiančiam individualių durų **gamybos užsakymus ir brėžinius**.
Ji nepriklauso nuo naršyklės programos ir serverio: visi duomenys įvedami programoje ir saugomi projekto failuose (`*.durys`).

Vienas failas – vienas **gamybos užsakymas**: numeris, terminas ir kelios durų pozicijos (VD1, VD2, …) su kiekiais.
Pozicijas galima pridėti, kopijuoti (pakeičiami tik skirtingi matmenys) ir šalinti.

Braižytojas įveda išmatuotą angą ir techninius parametrus (tarpus, staktos profilį, išlaidą, apvadus) ir parenka furnitūrą: vyrius, rankeną ir spyną.
Programa iš karto:

- apskaičiuoja staktos, varčios, filingų ar stiklo matmenis;
- patikrina technines taisykles (klaidos ir įspėjimai paryškinami formoje);
- sudaro gamybos brėžinį ir detalių sąrašą.

## Paleidimas

Reikia **JDK 17** ar naujesnės versijos. Maven diegti nereikia, nes jį atsisiunčia `mvnw` (Maven Wrapper).

```bash
# Windows
mvnw.cmd package
java -jar target\braizytojas.jar

# Linux / macOS
./mvnw package
java -jar target/braizytojas.jar
```

`target/braizytojas.jar` yra vienas paleidžiamas failas su visomis priklausomybėmis.
Projekto failą galima atidaryti iš karto: `java -jar target/braizytojas.jar projektas.durys`.

### Perkėlimas į kitą kompiuterį (be Java)

```bat
pakuoti.bat
```

Scenarijus surenka ir patikrina programą. Tada su `jpackage` paruošia aplanką `dist\Braizytojas` su `Braizytojas.exe`, į kurį įdėta Java, pavyzdžiais ir instrukcija `SKAITYK.txt`, ir supakuoja jį į `dist\Braizytojas-1.0.0-windows.zip` (~35 MB).

Kitame kompiuteryje (Windows 10/11, 64 bitų) ZIP išarchyvuojamas ir paleidžiamas `Braizytojas.exe`. Java diegti nereikia. Projektai `*.durys` perkeliami kaip įprasti failai.

**Svarbu: aplanko kelyje neturi būti lietuviškų raidžių** (pvz. `C:\Braizytojas`). Java 17 paleidiklis neranda įdėtos Java, jei kelyje yra simbolių, kurių nėra Windows ANSI koduotėje: `Braizytojas.exe` tyliai neatsidaro, o konsolėje rašoma „could not find java.dll“. Taip nutinka, pavyzdžiui, kai naudotojo vardas yra `Šarūnas`, o ZIP išarchyvuojamas į Darbalaukį.

Šią problemą sprendžia **`Paleisti.bat`** pakete:

- patikrina, ar ZIP išarchyvuotas visas ir ar Windows yra 64 bitų;
- jei aplanko kelyje yra ne lotyniškų raidžių, nukopijuoja programą į `C:\Users\Public\Braizytojas` (šis kelias visada be lietuviškų raidžių), sukuria darbalaukyje nuorodą „Duru braizytojas“ ir paleidžia programą iš ten;
- prieš atidarydamas langą bandomai paleidžia programą be lango. Jei nepavyksta, langas neužsidaro, parodo klaidą ir įrašo ją į `Braizytojas-paleidimas.txt`.

Paleidimo problemoms ištirti paketas taip pat turi:

- `Braizytojas-diagnostika.exe` – ta pati programa su konsolės langu, kuriame matomos paleidiklio ir Java klaidos;
- klaidos pranešimą: jei programa nepasileidžia dėl klaidos, parodomas pranešimas, o išsami informacija (Java, OS, klaidos eiga) įrašoma į `Braizytojas-klaida.txt` naudotojo aplanke.

## Užsakymo lapai ir medžiagų suvestinė

Sudaromi pagal įmonėje naudojamą užsakymo lapą:

- **Užsakymo lapai (A4, po dvi pozicijas; daug detalių turinti pozicija gauna visą lapą, o kas netelpa – tęsinio lapą):**
  - gamybos etapų žymų lentelė (priėmimo data, mechaninis cechas, apdailos baras, kaustymas, sandėlis, pagaminimo data);
  - užsakymo Nr., terminas, eskizas „Vaizdas iš varstymo pusės“ su matmenimis;
  - tipas, spalva, apvadų sujungimo kampai;
  - detalių lentelė (pavadinimas, profilis, ilgis, kiekis), įskaitant filingus ir stiklus (plotis × storis, aukštis);
  - apifrezuotas varčios matmuo, filingas, tarpinės, furnitūra ir pastabos.
- **Medžiagų suvestinė** (daug pozicijų – keli lapai)**:**
  - dažai (pagal spalvą), impregnatorius, gruntas ir tarpinės;
  - filingai ir stiklai m² pagal medžiagą ir storį, stiklajuostės metrais pagal profilį;
  - durų plotas ir dažomas plotas, medienos tūris pagal rūšį;
  - ruošinių suvestinė pagal pozicijas.

  Sąnaudų normos keičiamos skiltyje „Medžiagų sąnaudos“. Numatytosios (dažai 0,40 l/m², impregnatorius 0,085 l/m², gruntas 0,44 l/m², tarpinių atsarga 17 %, medienos išeiga 2,27) apskaičiuotos pagal užsakymą 3536, todėl jas verta patikrinti su daugiau užsakymų.

PDF eksportas ir spausdinimas apima visą užsakymą: užsakymo lapus, suvestinę ir kiekvienos pozicijos gamybos brėžinius.

### Varčios tipai

Parametras „Varčios tipas“:

| Tipas | Kaip įrengta |
| --- | --- |
| **Lygi** | Varčia lygi su staktos plokštuma; už jos staktoje išfrezuota išlaida (atrama) su tarpinės grioveliu. Staktos ruošinys = profilis + išlaidos plotis |
| **Užlaidinė, užlaida ant staktos (falcas staktoje)** | Varčia (be užlaidos) įeina į staktoje išfrezuotą falcą, užlaida guli ant staktos priekio ir išsikiša prieš ją per užlaidos storį. Falco gylis staktoje ir užlaida (varčia užeina ant staktos) fiksuoti – po 12 mm (formoje nerodomi). Parametrai: tarpas tarpinei už varčios (`SEAL_GAP`), užlaidos storis, šoninis tarpas falce. Matoma staktos juosta = profilis − falcas + tarpas − užlaida (pvz. 60 − 12 + 3 − 12 = 39). Užlaida turi prasidėti už apvado (apvadas užima 20 mm staktos), kitaip rodoma klaida |
| **Lygi, staktos falcas įeina į varčią** | Varčia lygi su staktos priekiu. Staktos priekyje paliekamas falcas (`JAMB_LIP_W` pločio, `JAMB_LIP_T` storio), kuris įeina į varčios krašto išpjovą; atramos už varčios nėra. Varčios kraštas – profilis + šoninis tarpas nuo staktos išorės (pvz. 40 + 3 = 43). Staktos ruošinys = profilis + falco plotis (40 + 12 = 52), likusi dalis nufrezuojama |

Numatytasis staktos plotis: lygiai varčiai visas plotis 40 mm (profilis 28 + išlaida 12); užlaidai ant staktos 52 mm (40 + falcas 12); staktos falcui, įeinančiam į varčią, 52 mm (profilis 40 + falcas 12). Pakeitus varčios kraštą, mazge B rodomas staktos plotis išlieka toks pat (pvz. įvedus 45, kitam tipui irgi 45 – užlaidai ir staktos falcui prie jo pridedamas falcas 12).

**Parametrų formoje** (kairėje) nerodomi išlaidos plotis, staktos falco plotis ir storis bei skiltis „Tarpai“ (šoniniai, viršutinis tarpai ir tarpas tarpinei). Jų reikšmės lieka projekte ir naudojamos skaičiavimuose; juos galima keisti „Durų dalių“ skydeliuose. Atskiros skilties „Anga ir siena“ nėra: angos plotis, aukštis, sienos storis ir arkos pakilimas yra skilties „Stakta“ viršuje. Skiltyje „Stakta“ po „Slenksčio“ pasirinkimu rodomas tik tam slenksčiui tinkantis laukas: be slenksčio ar su nuleidžiamu slenksčiu – „Tarpas iki grindų“, su mediniu slenksčiu – „Medinio slenksčio aukštis“ ir „Tarpas tarp varčios ir slenksčio“, su išlaida dar „Slenksčio išlaidos gylis“, „Tarpas iki slenksčio atramos“ ir griovelio tarpinei plotis bei gylis. Skiltyje „Varčia“ nerodomi užlaidos storis, filingų skaičius, stiklo įleidimas į falcą ir stiklajuostės plotis bei aukštis (jų reikšmės irgi lieka). Taip pat nerodomi lentų nuožulnumo plotis ir vidurinio skersinio centras nuo grindų. Filingo storis ten pasirenkamas iš sąrašo: 6, 8, 10, 12, 16, 18, 19, 22, 25 mm; jei projekte įrašytas kitoks storis, jis pridedamas prie sąrašo ir nepasikeičia. Skiltyje „Furnitūra“ liko tik vyrių tipas, rankena ir spyna: vyrių skaičius, aukštis ir padėtys, rankenos aukštis, spynos atstumas iki ašies ir atstumas tarp rankenos ir cilindro keičiami braižymo lange („Durų dalys → Furnitūra“, vyrius galima tempti). Skilčių „Gamyba (ruošiniai)“ ir „Brėžinys“ formoje nėra – naudojamos projekto (numatytosios) reikšmės.

**Apvadai** visada užeina 20 mm ant staktos nuo jos krašto sienos pusėje, abiejose pusėse vienodai; apvado storis visada 16 mm. Abu dydžiai fiksuoti ir formoje nerodomi; keičiamas tik apvado plotis.

Ankstesnis tipas „Užlaidinė (stakta su užlaida)“ pašalintas. Seni projektai su juo atidaromi kaip „užlaida ant staktos“: užlaida ir varčios pusės apvado juosta perskaičiuojamos taip, kad varčios ir apvadų matmenys nepasikeistų (pvz. užlaida 21 → falcas 12, užlaida 12; apvado juosta 47 → 26 nuo užlaidos).

### Pavyzdys: užsakymas 3536

[pavyzdziai/uzsakymas-3536.durys](pavyzdziai/uzsakymas-3536.durys) – šešios vidaus durys pagal tikrą užsakymo lapą.
Programa apskaičiuoja visus to lapo matmenis:

- staktos šonai (H − 60 + 12) ir viršus (W);
- užlaidinė varčia, užlaida ant staktos (W − 120 + 42 × H − 60 + 21 − 10; falcas 12, užlaida 12);
- varčios šonai (+5 mm) ir skersiniai (su 82,5 mm spygliais);
- filingas (įleidimas 17,5 mm);
- apvadai 90° kampu su 47 ir 33 mm matoma staktos juosta.

Atitiktį tikrina testas `SampleOrderTest`. Failo formatas leidžia bendrus visoms pozicijoms parametrus rašyti `door.all.*` raktais.

## Ką sudaro brėžinys

**1 lapas (A4, gulsčias) – gamybos brėžinys**

- **Priekinis vaizdas.** Rodo staktą, apvadus su 45° sandūromis ir varčią su filingais arba stiklu. Rėminės varčios karkaso lentos matomos: statramsčiai per visą varčios aukštį, skersiniai tarp jų (arkinės ar laisvo kontūro varčios viršutinis skersinis seka kontūrą), filingai su profiliu (vidinis laukas ir įstrižos kampų linijos). Tos pačios lentos rodomos užsakymo lapo ir pasiūlymo eskizuose, furnitūros lape ir braižymo lange. Nematomos briaunos braižomos brūkšnine linija.
- **Furnitūra ir žymės.** Pažymėti vyriai, rankena, cilindras ir spynos korpusas, varstymo trikampis ir pjūvio A–A žymė.
- **Priekinio vaizdo matmenys:** angos plotis ir aukštis (stakta statoma tiesiai į angą, be montavimo tarpo).
- **Pjūvis A–A.** Projekcijoje sulygiuotas su priekiniu vaizdu. Perpjautos detalės užbrūkšniuotos: siena 45°, mediena 135°. Taip pat rodomas varstymo lankas; matmenys – angos plotis ir sienos storis.
- **Mazgas B** – staktos, išlaidos, apvadų ir varčios krašto pjūvis stambesniu masteliu su pagrindiniais matmenimis (be nuorodų į detales). Lygiai varčiai stakta yra L formos: išlaida išfrezuota pačioje staktoje (nuo varčios iki staktos galo), jos paviršiuje prie varčios – tarpinės griovelis (4×5 mm). Staktos sienos pusėje parodyta montavimo išėma, varčios kampai užapvalinti, o paslėpti vyriai nubraižomi kaip plokštelės staktoje ir varčios krašte.
- **Mazgas C** (apačioje dešinėje) – vertikalus pjūvis per varčios apačią: tarpas iki grindų arba medinio slenksčio (ir slenksčio aukštis), slenksčio išlaida (laiptelis už varčios), nuleidžiamo slenksčio išfrezavimas. Priekiniame vaizde pažymėtas apskritimu „C“. Matmenis galima keisti brėžinyje: tarpą iki grindų (be slenksčio ar su nuleidžiamu), su mediniu slenksčiu – tarpą iki slenksčio ir slenksčio aukštį; su išlaida – tik slenksčio aukštį (kiti išlaidos dydžiai keičiami formoje).
- **Specifikacijos** 1 lape nėra – visos detalės pateiktos 2 lape (detalių sąraše). Pastabų ir spaudo nėra nė viename lape; brėžinio Nr., data ir lapo numeris (pvz. „Lapas 2 / 3“) visuose trijuose lapuose rašomi viena eilute viršutiniame dešiniajame rėmelio kampe.

Vaizdų mastelis (1:10–1:50) ir mazgo mastelis (1:1–1:10) parenkami automatiškai, kad viskas tilptų lape.

**Matmenų keitimas tiesiai brėžinyje.** Programos lange užvedus pelę ant gamybos brėžinio matmens, jis paryškinamas mėlynai. Spustelėjus jo vietoje atsiranda įvedimo laukas: įrašykite naują reikšmę ir spauskite Enter (Esc – atšaukti). Pasikeičia susietas parametras, parametrų forma ir visi lapai.

Gamybos brėžinyje (1 lapas) paliekami tik pagrindiniai matmenys: priekiniame vaizde angos plotis ir aukštis, pjūvyje A–A – angos plotis ir sienos storis (tik rodomi), mazge B – staktos plotis, apvado plotis, varčios ir sienos storis. Lygiai varčiai tarp varčios ir išlaidos paliekamas 5 mm tarpas tarpinei („Tarpas tarpinei už varčios“).

| Matmuo brėžinyje | Ką keičia |
| --- | --- |
| Priekinis vaizdas: 900 ir 2080 | Angos plotį ir aukštį |
| Mazgas B | Staktos plotį (lygiai varčiai – visą su išlaida, kitoms – profilį), apvado plotį, varčios storį, sienos storį |
| Mazgas C | Tarpą iki grindų (be slenksčio ar su nuleidžiamu); su mediniu slenksčiu – tarpą tarp varčios ir slenksčio bei slenksčio aukštį; su išlaida – tik slenksčio aukštį |

Furnitūros lapo (3 lapas) matmenys – tik peržiūrai. Jei reikšmė už parametro ribų, ji apribojama, o būsenos juostoje parašoma leistina sritis. Laisvas praėjimas ir spynos korpuso matmenys nekeičiami (jie apskaičiuojami arba priklauso nuo spynos).

**2 lapas (A4, stačias) – detalių sąrašas.** Jame yra visos staktos dalys (lygiai varčiai – su išfrezuota išlaida: ruošinio storis = profilis + išlaidos plotis, atskirų išlaidos juostų nėra), varčia, filingai arba stiklas, apvadai ir furnitūra su kiekiais, galutiniais matmenimis, medžiaga ir pastabomis.

**3 lapas (A4, stačias) – furnitūros išdėstymas:**

- varčios kraštas vyrių pusėje su visų vyrių padėčių matmenų grandine;
- spynos ir rankenos zona stambiu masteliu: atstumas iki ašies, atstumas tarp rankenos ir cilindro, korpuso matmenys, skląstis ir sklendė;
- furnitūros specifikacija ir vyrių apkrovos patikra.

## Furnitūra

| Grupė | Pasirinkimai | Ką keičia |
| --- | --- | --- |
| Vyriai | Įsukami (cilindriniai), kortiniai (užlaidiniai), paslėpti (3D reguliuojami); skaičius, aukštis, padėtys | Brėžinio žymėjimą (paslėpti – brūkšnine linija), leistiną apkrovą, mažiausią varčios storį |
| Slenkstis | Be slenksčio, medinis (aukštis ir tarpas iki varčios – varčia prasideda virš slenksčio), medinis su išlaida (po varčia slenkstis nufrezuotas 12 mm žemiau, tarpas iki varčios matuojamas nuo nufrezuoto paviršiaus, todėl varčia 12 mm aukštesnė; už varčios ir 5 mm tarpo – atrama per visą slenksčio aukštį, jos šone, atsuktame į varčią, viduryje – 4×6 mm griovelis tarpinei; visi šie dydžiai keičiami; po frezavimo slenkstyje turi likti bent 8 mm, griovelis turi tilpti atramos šone), nuleidžiamas automatinis (varčios apačioje) | Varčios aukštį, slenkstį detalių sąraše ar furnitūroje, kainą, brėžinį ir pastabas |
| Rankena | Ant rozetės (cilindras po rankena) arba „Spyna virš rankenos“ (rankenos aukštis tas pats, cilindras – virš jos); aukštis nuo grindų | Brėžinio žymėjimą, spynos korpuso vietą, tikrinimą, ar rozetė neužlips ant filingo ar stiklo |
| Spyna | Tik skląstis, su raktu (BB), cilindrinė (PZ), sanmazgo (WC), magnetinė; atstumas iki ašies, atstumas tarp ašių | Cilindrą, rakto angą ar WC fiksatorių brėžinyje; korpuso dydį; detalių sąrašą (pvz., cilindro ilgis pagal varčios storį, sklendės plokštelė) |

Tikrinama, ar:

- vyriai išlaiko apytikslę varčios masę;
- paslėptiems vyriams pakanka varčios storio;
- rėminėje ar įstiklintoje varčioje spynos korpusas telpa į statramstį;
- atstumas tarp rankenos ir cilindro yra standartinis pasirinktam spynos tipui (pvz., PZ – 72, 85, 90 mm).

## Durų braižymo langas: laisvas kontūras ir varčios dizainas

Mygtukas **„Braižyti duris…“** įrankių juostoje (arba **Ctrl+D**, meniu „Vaizdas“) atidaro atskirą langą per visą ekraną. Jame matomos visos durys: siena, stakta, apvadai, varčia ir furnitūra. Lange yra liniuotės (mm nuo durų vidurio ir grindų), tinklelis ir žymeklio koordinatės.

Lango viršuje yra ryški mėlyna antraštė „DURŲ BRAIŽYMAS – VD1“ (pozicijos žymė), kad jis nesimaišytų su pagrindiniu langu, ir mygtukas **„Baigti ir grįžti į projektą“**. Pakeitimai į projektą įrašomi iš karto, todėl mygtukas tik uždaro braižymo langą ir parodo pagrindinį.

Langas valdomas pele, režimų ir įrankių perjungti nereikia. Įrankių juostoje yra elementai, **tinklelis** su žingsniu, **simetrija**, atšaukimas, mastelis ir mygtukas **„Pagalba“** (F1) – jis atidaro pelės valdymo atmintinę atskirame lange. Užvedus pelę objektas paryškinamas, o žymeklis parodo, kaip jį galima tempti.

| Veiksmas | Ką daro |
| --- | --- |
| Kairio mygtuko tempimas | Tempia tai, kas po pele: kontūro tašką, kraštinę (perstumiama lygiagrečiai), kraštinės vidurio ○ rankenėlę (lankas), dizaino elementą, jo kampą (dydis) arba vyrį |
| Karkaso lentų tempimas | Rėminėje ir įstiklintoje varčioje: statramsčio vidinis kraštas – statramsčių plotis (abiejų), viršutinio / apatinio skersinio kraštas – jo plotis, vidurinio skersinio kraštas – plotis (kitas kraštas lieka), visas vidurinis skersinis – perkeliamas aukštyn / žemyn (parametras „Vidurinio skersinio centras nuo grindų“, 0 – rankenos aukštyje). Pločiai ir vidurinio skersinio aukštis (↕) rodomi ant lentų ir keičiami spustelėjus; dešinio mygtuko meniu – grąžinti skersinį į rankenos aukštį arba numatytuosius lentų dydžius |
| Dvigubas spustelėjimas | Kraštinėje – įterpia tašką, ant taško – jį pašalina, ant elemento – pereina į jo matmenų laukus |
| Dešinys spustelėjimas | Meniu pagal objektą: taškas (šalinti, koordinatės), kraštinė (įterpti tašką, tiesi / lenkta, stačiakampė forma), elementas (kopijuoti, veidrodiškai, centruoti, šalinti), vyris (pridėti, pašalinti, išdėstyti tolygiai), tuščia varčios vieta – **„Pridėti čia“** (filingas, stiklas, griovelis) |
| Spustelėjimas ant skaičiaus | Jo vietoje atsiranda įvedimo laukas: įrašykite naują reikšmę ir spauskite Enter (Esc – atšaukti). Jei skaičius užlipa ant kontūro taško, lanko ar elemento rankenėlės (pvz. išlenkus staktą ar sumažinus mastelį), spustelėjus imamas taškas – jį galima tempti. Keičiami kraštinių ilgiai (apačia – angos plotis, šonai – aukštis, lenkta kraštinė – spindulys), vyrių aukščiai, pasirinkto elemento atstumai iki varčios kraštų, plotis ir aukštis |
| Ratukas | Mastelis ties žymekliu |
| Vidurinio arba dešinio mygtuko tempimas, tarpas + kairysis | Vaizdo stumdymas; dvigubas vidurinio spustelėjimas – visas vaizdas |
| **F**, **Esc**, **Delete**, rodyklės | Visas vaizdas; nuimti pasirinkimą; šalinti pasirinktą; pastumti (su Shift – 10 kartų toliau) |
| **Ctrl+Z** / **Ctrl+Y** | Atšaukti / grąžinti |

Pasirinkus elementą, prie jo rodomi atstumai iki varčios kairės, dešinės ir apačios. Dešinėje esantis savybių skydelis rodo pasirinkto objekto (kontūro ar elemento) laukus, o veiksmai su juo (tiesi / lenkta kraštinė, stačiakampė forma, kopijuoti, veidrodiškai, centruoti, šalinti, pašalinti visus elementus) – dešinio mygtuko meniu.

### Langai šalia durų

Mygtukas „Langas“ prideda langą kaip kaladėlę: viršdurį (virš durų, durų pločio) arba šoninį langą kairėje ar dešinėje (durų aukščio). Langų gali būti keli; kiekvienas turi savo staktą, kol kas – tik nevarstomas stiklas su stiklajuostėmis.

- Langą galima tempti pele, o jo kraštus – keisti; kraštai prisitraukia prie durų ir kitų langų kraštų. Langai negali persidengti su durimis ar tarpusavyje.
- Pasirinkto lango plotį, aukštį, padėtį, staktos profilį ir viršaus lenkimą (arką) galima įvesti dešinėje esančioje kortelėje arba spustelėjus matmenį brėžinyje. „Delete“ ištrina langą.
- **Lango kampo pašalinimas.** Pasirinkto lango kortelėje mygtukas „Pašalinti kampą“ (arba dešinys spustelėjimas ant lango → „Pašalinti kampą“, prie pat kampo – „Pašalinti šį kampą“): pasirenkamas vienas iš keturių kampų, gretimi sujungiami įstriža kraštine – iš stačiakampio lieka trikampis. Langas tampa laisvo kontūro, todėl taškus galima toliau tempti; „Stačiakampis“ kampą grąžina.
- **Laisvo kontūro langas.** Kortelėje „Laisvas kontūras“ (arba dešiniuoju pelės mygtuku ant lango, arba dukart spustelėjus pasirinkto lango kraštinę) lango forma keičiama kaip durų kontūras: taškus (kvadratėliai) galima tempti – jie prisitraukia prie durų ir kitų langų taškų; kraštinės vidurio rutuliuką tempiant kraštinė išlenkiama (arti tiesios – vėl tiesi); dukart ant kraštinės ar rutuliuko – naujas taškas, dukart ant taško ar „Delete“ – taškas pašalinamas. Forma visiškai laisva (ir apačia gali būti nuožulni ar lenkta), tik kraštinės negali kirstis. Plotis ir aukštis kortelėje ištempia visą kontūrą; „Stačiakampis“ grąžina paprastą langą. Langai negali persidengti plotu (tikrinamas tikras kontūras, ne gabaritai).
- Pakeitus durų angos dydį, dešinėje ir viršuje esantys langai pasislenka, o durų aukščio šoniniai langai ir durų pločio viršdurys keičia dydį kartu.
- Langai įrašomi projekto faile ir rodomi brėžinio priekiniame vaizde su matmenimis.
- Langų stakta: stiklajuostės pusėje (varčios pusėje) išfrezuotas stiklajuostės pločio (15 mm) falcas, stiklas įeina į jį „Stiklo įleidimas į falcą“, kitoje pusėje remiasi į staktos atšaką. Priekiniame vaizde stiklajuostė matoma staktos falce, lygiai su angos kraštu.
- Apvadai: durys ir kiekvienas langas turi savo apvadus (20 mm ant staktos, kaip durų). Kur dvi staktos susiglaudžia, dedamas vienas apvadas, centruotas per siūlę (po pusę pločio ant abiejų staktų). Išoriniuose kampuose – pagal durų apvadų sujungimą (45° ar 90°), kitur horizontalus apvadas eina per sandūrą, vertikalus baigiasi ties juo. Arkinio lango viršaus apvadas – lenktas. Laisvo kontūro lango kraštinės, kurios nėra lango gabaritų šonuose (lankai, nuožulnios), turi atskirus apvadus lygiagrečiai kontūrui, sujungiamus įstrižai; prie siūlės toks apvadas baigiasi ties siūlės apvadu, prie grindų – ties grindimis. Taip pat ir arkinėms ar laisvo kontūro durims su langais: jei lango kraštinė sutampa su durų arka (lenkta siūlė), dedamas vienas lenktas apvadas, centruotas per siūlę.
- Detalių sąraše kiekvienas langas (L1, L2, …) turi savo eilutes: staktos šonai per visą aukštį, viršus ir apačia įleidžiami tarp jų (kaip durų staktoje, „Statramsčio įleidimas“), gylis – kaip durų staktos (sienos storis), storis – lango profilis; stiklas – anga ir įleidimas į falcą („Stiklo įleidimas į falcą“) iš kiekvienos pusės; stiklajuostės 15 mm pločio. Arkinio lango viršus – lenkta detalė, stiklas ir stiklajuostė – pagal lanką. Laisvo kontūro lango kiekviena kraštinė – atskira staktos detalė („staktos apačia“, „šonas“, „viršus“, „dalis (nuožulni)“, „dalis (lenkta)“ su spinduliu ir styga), galai įstrižai pusiau kampo; stiklas – pagal šabloną (gabaritai su įleidimu), stiklajuostės – kiekvienai kraštinei.
- Kai detalių sąrašas netelpa viename lape, jis tęsiamas kitame (lapų numeracija pasikeičia), programoje lapai rodomi vienas šalia kito.
- Kainoje langų mediena, stiklas ir dažymas skaičiuojami iš detalių, darbas – kainyno eilute „Lango gamyba“ (valandos už langą), arkiniam langui pridedama arkos priemoka; apvadų darbo valandos skaičiuojamos durims ir kiekvienam langui.
- Patikra: po stiklo falcu lango staktoje turi likti bent 15 mm.

- Pjūvis A–A kerta šoninius langus (siena – už jų, matmenys – kiekvieno lango ir bendras), pjūvis B–B – langus virš durų. Langai patenka ir į viso užsakymo DXF.
- Užsakymo lapo ir Word pasiūlymo eskize – langai su matmenimis (L1, L2, …) ir bendri gaminio matmenys; pasiūlymo aprašyme – langų sąrašas.
- Pjūviuose laisvo kontūro langas kertamas pjūvio aukštyje (A–A) ar linijoje (B–B) – rodoma ten esanti lango dalis.
- Patikra: laisvo kontūro lango kraštinės negali kirstis, staktai turi likti vietos stiklui (per siauri kampai – klaida); po stiklo falcu staktoje turi likti bent 15 mm; stiklo įleidimas turi tilpti po stiklajuoste; siūlės apvadas neturi užeiti ant stiklo (pusė apvado pločio ne didesnė už lango profilį).

### Dvivėrės durys

Formoje „Durys“ – viengubės arba dvivėrės (braižymo lange – „Durų dalys → Varčia“; ten pat keičiami tarpas tarp varčių ir aktyviosios varčios plotis). Dvivėrėse aktyvioji varčia (su spyna ir rankena) yra vyrių pusėje („Vyrių pusė“), pasyvioji – kitoje.

- „Aktyviosios varčios plotis“ (0 – abi matomos varčių dalys lygios); pasyvioji gauna likusį plotį. Tarp varčių – „Tarpas tarp varčių“ (3 mm).
- Varčių susitikimo kraštuose – falcas per pusę varčios storio, 12 mm gylio: aktyviosios užlaida varstymo pusėje dengia pasyviosios kraštą. Staktos sandūra – tokia pati kaip viengubų durų (pagal varčios kraštą).
- Kiekviena varčia turi savo dizainą: „Pasyviosios varčios konstrukcija“ formoje, braižymo lange – mygtukas „Kita varčia“ arba spustelėjimas ant kitos varčios (ji rodoma pašviesinta).
- Pasyvioji varčia: du įleidžiami špingaletai susitikimo krašte (viršutinis – į staktą, apatinis – į grindis ar slenkstį), spynos priešplokštė, pasirinktinai – netikra rankena („Pasyviosios varčios rankena“).
- Priekiniame vaizde, pjūvyje A–A (abi varčios, falcinė sandūra, du varstymo lankai), DXF, užsakymo ir Word eskizuose – abi varčios; pjūvis B–B eina per aktyviąją varčią.
- Detalių sąraše kiekvienos varčios detalės pažymėtos „(aktyvioji)“ / „(pasyvioji)“, staktos šonai – abu su vyrių išdrožomis, staktos viršuje – špingaleto lizdas; vyrių – dvigubai, špingaletai, jų lizdai, priešplokštė. Ruošinių suvestinėje – eilutė kiekvienai varčiai.
- Furnitūros lape – pasyviosios varčios susitikimo kraštas su špingaletais ir priešplokšte, abiejų varčių masė ir vyrių apkrova.
- Kainoje – kiekvienos varčios gamyba pagal jos konstrukciją, špingaletai, netikra rankena ir „Pasyviosios varčios furnitūra“ (valandos); pasiūlymo aprašyme – varčių pločiai.
- Arkinės ir laisvo kontūro dvivėrės: viena arka (kontūras) per abi varčias, kiekviena varčia nukerpama pagal savo lanko dalį; varčios šonai sandūroje ilgesni už šonus prie vyrių (detalių sąraše – atskiros eilutės), špingaletas viršuje – po lanku.
- Patikra: pasyviosios matoma dalis – bent 250 mm; tikrinamos abi varčios (pasyviosios pranešimai pažymėti).

### Durų kontūras

Durys nebūtinai stačiakampės: laisvai braižoma angos forma, o stakta, išlaida, varčia ir apvadai sudaromi lygiagrečiai jai.

- **Taškai.** Apatiniai kampai (1 ir 2 taškai) keičia plotį į savo pusę, šonų viršai (3 ir paskutinis taškai) – savo šono aukštį ir plotį. Koordinatės skaičiuojamos nuo durų vidurio.
- **Kraštinės.** Tempiama kraštinė perstumiama lygiagrečiai: šonas – keičia plotį, viršus – aukštį (su simetrija abu šonai juda kartu). Kraštinės viduryje yra apskrita rankenėlė: ją tempiant kraštinė išlinksta lanku (rodomas ilgis ir spindulys).
- **Taškų pridėjimas ir šalinimas** – dvigubu spustelėjimu arba dešinio mygtuko meniu.
- **Tiesi / lenkta kraštinė.** Lanko pakilimą ir taško koordinates galima įvesti tiksliai savybių skydelyje.
- **Simetrija.** Kai ji įjungta, keičiama ir simetriška kontūro pusė.
- **Stačiakampė forma** grąžina įprastas duris.
- **Apribojimai.** Apačia (slenkstis) ir šonai prie grindų lieka vertikalūs, nes ant jų tvirtinami vyriai ir spyna. Kontūras negali būti platesnis už apačią.
- **Angos matmenys.** Angos plotis ir aukštis imami iš kontūro. Pakeitus juos parametrų formoje, kontūras proporcingai ištempiamas.

Laisvo kontūro varčia gaminama kaip plokštė. Jei pasirinkta rėminė konstrukcija, ji automatiškai pakeičiama į „Laisvas dizainas“.

Detalių sąraše kiekviena kontūro kraštinė pateikiama kaip atskira staktos ar apvado detalė. Nurodomas jos ilgis (lenktoms – išskleistas lanko ilgis, spindulys ir styga) ir galų pjūvio kampai. Vienodos detalės sujungiamos į vieną eilutę.

Paprasta apvali arka tebėra parametras „Arkos pakilimas“ (grupė „Anga“). Ji braižymo lange atidaroma kaip kontūras, kurį galima toliau keisti.

### Varčios dizainas

Elementai braižomi pasirinkus jį viršutinėje juostoje ir tempiant pele ant varčios arba dešiniu spustelėjimu ant varčios („Pridėti čia“). Nubraižius elementą konstrukcija automatiškai tampa „Laisvas dizainas“.

**Karkaso lentos.** Rėminės ar įstiklintos varčios lentos (statramsčiai, viršutinis ir apatinis skersiniai) lieka ir įdėjus stiklą, filingą ar kitą elementą, ir pakeitus kontūrą – jos visada seka varčios kraštą (lenktas ar nuožulnus viršus – lenktas viršutinis skersinis). Aklinai ar plokštinei varčiai lentas galima pridėti meniu „Pridėti karkaso lentas“.

- **Vidinės lentos.** Dešiniu spustelėjimu ant varčios – „Įdėti horizontalią lentą čia“ arba „Įdėti vertikalią lentą čia“; lentų galima dėti kiek reikia. Lentą galima tempti visą (perkeliama) arba už krašto (keičiamas plotis, kitas kraštas lieka vietoje), o jos plotį ir padėtį – įvesti spustelėjus skaičių. Dešiniu spustelėjimu ant lentos – „Išimti šią lentą“. Horizontalios lentos ištisinės tarp statramsčių, vertikalios – dalijamos ties horizontaliomis. Rėminės ar įstiklintos varčios vidurinis skersinis tampa pirmąja vidine lenta.
- **Lentų išdėstymas** (dešiniu spustelėjimu ant lentos ar varčios): „Centruoti šią lentą“ – tarp kaimyninių lentų ar kraštinių; „Centruoti vertikalias / horizontalias lentas kartu“ – visa grupė į lauko vidurį, tarpai tarp lentų nekinta; „… vienodais tarpais“ – visi laukai tarp tos krypties lentų vienodo pločio.
- **Nuožulnumas (nusileidimas).** Prie lentų, kurios su nuožulnumu, aplink laukus braižoma profilio juosta su įstrižomis kampų linijomis. Nuožulnumas nustatomas visam laukui (filingui ar stiklui): dešiniu spustelėjimu lauke, ant jo užpildo arba ant lentos – varnelė „Su nuožulnumu aplink šį lauką“. Išjungus visos to lauko sienos be nuožulnumo, kiti laukai nekeičiami; ant lentos krašto keičiamas tos pusės laukas, lentos viduryje – abu laukai prie jos. Pasirinktų vidinių lentų skydelyje varnelė keičia visus laukus prie tų lentų. Laukas išlieka ir perkėlus lentas. Plotis bendras: „Nuožulnumo plotis…“, „Durų dalys → Varčia“ arba parametrų formoje (0 – be nuožulnumo, numatyta 30 mm).
- **Stiklajuostės.** Pasirinkto stiklo savybėse – „Stiklajuostės plotis“ ir „aukštis“ (kiekvienam stiklui savi; plotis 0 – stiklas griovelyje). Su stiklajuostėmis stiklas įstatomas į falcą: jo matmuo = anga + 2 × „Stiklo įleidimas į falcą“ (varčios parametras). Stiklajuostės vienoje pusėje; detalių sąraše – horizontalios ir vertikalios (galai 45°), arkinio stiklo – apačia, šonai ir lenkta, apvalaus – lenkta. Įstiklintos varčios stiklui stiklajuostės nustatomos varčios parametruose.
- **Dekoratyvinės stiklajuostės.** Juostelės, klijuojamos ant stiklo vien dėl vaizdo: vienas didelis stiklas (paketas) atrodo padalytas į mažesnius vienodus langelius, o pats stiklas ir jo matmenys nesikeičia. Pasirinkto stiklo ar lango šalia durų savybėse – „Langeliai pločiu“ ir „Langeliai aukščiu“ (1 – nedalijama, iki 12), „Juostelės plotis“ (numatyta 20 mm), „Juostelės storis“ (8 mm) ir „Abiejose stiklo pusėse“; dažniausi išdėstymai – ir dešinio spustelėjimo meniu. **Laisvas išdėstymas:** pasirinktame stikle kiekvieną juostelę galima tempti pele (prisitraukia prie vidurio ir tinklelio, Alt – laisvai), spustelėjus atstumą iki stiklo krašto – įvesti tikslų, stumti rodyklėmis, pašalinti klavišu Delete; dešinio spustelėjimo meniu – „Pridėti vertikalią / horizontalią čia“ ir „Vienodi langeliai“. Pakeitus stiklo dydį juostelių vietos keičiasi proporcingai; jų atstumai nuo stiklo krašto surašomi detalių sąrašo pastaboje. Vertikalios juostelės ištisinės, horizontalios – atkarpomis tarp jų; arkiniame, apvaliame ar laisvos formos stikle apkerpamos pagal kontūrą. Matomos brėžiniuose ir pjūviuose, detalių sąraše – atskiros eilutės, medžiagų suvestinėje – metrais, kainoje – mediena. Patikra įspėja, jei langelis mažesnis nei 30 mm ar juostelė išsikiša iš varčios.
- **Lauko užpildymas.** Dešiniu spustelėjimu lauke tarp lentų – „Užpildyti šį lauką (tikslus dydis)“: stiklo paketas, stiklas arba filingas tiksliai lauko dydžio (stačiakampis, po arka – forma „su arka“, kitur – laisva forma). Detalių sąraše jo matmenys – su įleidimu į griovelį iš abiejų pusių. Perkėlus lentą ar pakeitus jos plotį, užpildai persitvarko pagal naujus laukus (išėmus lentą tarp dviejų užpildų – lieka vienas per visą lauką).
- Varčia su lentomis detalių sąraše išskaidoma į statramsčius, skersinius, vidinius skersinius ir vidinių statinių lentų dalis (su spygliais).

| Elementas | Formos |
| --- | --- |
| **Filingas** | stačiakampis (su kampų spinduliu), su arka |
| **Stiklas** | stačiakampis, su arka, apskritimas |
| **Frezuotas griovelis** | linija, rėmelis, apskritimas; nustatomi frezos plotis ir gylis |

Mygtuke **Daugiau ▾** (ir meniu „Pridėti čia“) yra papildomi elementai:

| Elementas | Kas tai | Detalių sąraše ir kainoje |
| --- | --- | --- |
| **Juosta** (horizontali, vertikali) | Dekoratyvinė lentelė, užklijuojama ant varčios | Mediena: ilgis × plotis × storis (numatytas 10 mm) |
| **Dekoratyvinis profilis** (rėmelis, linija) | Užklijuojamas profilis; „Frezos plotis“ – profilio plotis (numatytas 20 mm) | Mediena: ilgis pagal išorinį kontūrą × plotis × storis (15 mm) |
| **Įdėklas** (stačiakampis, apvalus) | Varčioje frezuojama kišenė ir į ją įklijuojamas įdėklas; „Griovelio gylis“ – kišenės gylis | Įdėklas (numatyta fanera, storis = gylis); CNC kišenės kontūras, eilutė „CNC kišenės įdėklams“ |
| **Papildoma rankena** | Antra rankena ar traukiklis ant varčios | Furnitūra su padėtimi; eilutė „Papildomos rankenos“ |
| **Laisva forma** | Filingas ar stiklas iš laisvai sudėtų taškų | Kaip filingas ar stiklas; pastaba „laisva forma (N kampų)“ |

Laisva forma braižoma spaudžiant taškus ant varčios: dvigubas spustelėjimas arba Enter užbaigia, Backspace atšaukia paskutinį tašką, Esc nutraukia. Pasirinktos laisvos formos kiekvieną tašką galima tempti. Savybių skydelyje bet kurį elementą galima paversti „Laisva forma“, o rūšį pakeisti, pvz., į stiklą. Juostos, profiliai ir rankenos CNC nefrezuojami, todėl į DXF nepatenka.

Elementą galima tempti ir tiksliai nustatyti savybių skydelyje (X, Y nuo varčios apatinio kairiojo kampo). Pilka zona rodo spynos korpusą. Elementus galima dėti iki pat varčios krašto – patikra tik tikrina, kad jie neišeitų už varčios.

Pasirinkto elemento rankenėlės:

- **kampų kvadratėliai** keičia dydį;
- **kraštinių vidurio kvadratėliai** keičia tik plotį arba aukštį, o priešinga pusė lieka vietoje;
- **apskritimas virš elemento** suka elementą: kampas keičiasi kas 1°, su Shift – kas 15°, prie 0°, 45° ir 90° prisitraukia.

Pasuktą elementą taip pat galima tempti už kampų ir kraštinių – matmenys keičiami jo paties ašyse.

Pasirinkus elementą rodomi atstumai iki varčios kraštų arba iki artimiausių gretimų elementų. Spustelėjus skaičių galima įvesti tikslų atstumą.

**Keli objektai: elementai, vidinės lentos, staktos taškai, grupės**

| Veiksmas | Kaip |
| --- | --- |
| Pridėti ar išimti iš pasirinkimo | Shift arba Ctrl + spustelėjimas (ant elemento, vidinės lentos ar staktos kontūro taško) |
| Pasirinkti rėmeliu | Tempti pele tuščioje vietoje (pasirenkami visiškai patekę elementai, vidinės lentos ir kontūro taškai) |
| Pasirinkti visus | Ctrl+A (elementai ir vidinės lentos) |
| Perkelti, pastumti, šalinti kartu | Tempti, rodyklės, Delete (elementai ir lentos juda kartu; lentų užpildai seka lentas) |
| Keisti kelių elementų dydį | Tempti bendrų ribų kampo ar kraštinės rankenėlę (kampas su Shift – proporcingai, Alt – be prisitraukimo); skydelyje X, Y, plotis ir aukštis – visų kartu |
| Bendros savybės | Pakeista rūšis, forma, frezos plotis, gylis, storis, medžiaga, spalva ir kt. pritaikoma visiems pasirinktiems elementams |
| Lentų plotis ir nuožulnumas | Skydelyje „Pasirinktos lentos“, tempiant vienos pasirinktos lentos kraštą arba įvedus jos plotį – visoms pasirinktoms vidinėms lentoms |
| Keli staktos taškai | Tempti kartu, rodyklės, Delete (apatinių kampų ir šonų viršaus taškai neišimami) |
| Visų durų dydis | Rėmeliu pažymėjus visas duris – aplink angą oranžinės rankenėlės: tempiant keičiamas angos plotis ir aukštis, elementai ir lentos prisitaiko kaip pritaikant katalogo dizainą; apačia lieka ties grindimis |
| Grupuoti / išgrupuoti | Ctrl+G / Ctrl+Shift+G (spustelėjus vieną grupės narį pasirenkama visa grupė) |
| Užrakinti / atrakinti | Ctrl+L |
| Kopijuoti, įklijuoti, dubliuoti | Ctrl+C, Ctrl+V, Ctrl+D (kopijos pastumiamos, grupės gauna naujus numerius) |

Skydelyje „Išdėstymas“ ir dešinio spustelėjimo meniu „Lygiuoti“ keli elementai lygiuojami tarpusavyje (kairė, vidurys, dešinė, apačia, viršus), o vienas – pagal varčią. „Tarpai“ sudaro vienodus tarpus tarp 3 ir daugiau elementų.

**Durų dalys.** Spustelėjus staktą, apvadą ar rankeną (dvigubai – tuščią varčios vietą), arba mygtukais „Durų dalys“ dešinėje, rodomi jų matmenys ir parinktys:

- anga ir siena;
- stakta;
- varčia – viengubės ar dvivėrės durys, tipas, vyrių pusė, tarpas tarp varčių ir aktyviosios varčios plotis (tik dvivėrėms), storis, tarpai;
- apvadai;
- furnitūra – vyriai, rankena, spyna.

Jie susieti su projekto parametrais, todėl pakeitimas iš karto matomas brėžiniuose, detalių sąraše ir kainoje (Ctrl+Z atšaukia).

**Ornamentai iš DXF ir SVG.** Mygtukas „Ornamentas“ – raštas (garbanos, gėlės, monograma, logotipas) iš failo įdedamas kaip frezuojamas griovelis:

- DXF: linijos, polilinijos (su lankais), lankai, apskritimai, elipsės, splainai; koordinatės – mm, raštas paliekamas tikro dydžio, jei telpa į varčią;
- SVG: keliai (tiesės, Bezier kreivės, lankai), linijos, polilinijos, stačiakampiai, apskritimai, elipsės, grupių transformacijos; sutalpinamas į varčią;
- susiliečiančios linijos sujungiamos į ištisas (frezavimui), raštas centruojamas varčioje;
- toliau – kaip kitas elementas: tempiamas, keičiamas dydis, pasukamas, atspindimas; frezos plotis ir gylis – savybėse;
- tempiant elementą (ornamentą ar bet kurį kitą) jo kraštai ir vidurys, o keičiant dydį – tempiamas kraštas prisitraukia prie kitų elementų, lentų ir varčios kraštų bei vidurio (rausva kreipiamoji linija); lentos su nuožulnumu – ir prie nuožulnumo vidinės linijos; laikant **Alt** – laisvai;
- CNC DXF – frezos centro linijos, detalių sąraše ir kainoje – frezavimo ilgis; įrašomas projekte, variantuose ir kataloge.

Bandymų failai ornamentams ir fonui – aplanke `pavyzdziai/bandymai` (DXF, SVG, PNG, JPG); žingsniai ir laukiami rezultatai – `pavyzdziai/bandymai/BANDYMAI.md`.

**Kliento eskizas fone.** Mygtukas „Fonas“ braižymo lango juostoje:

- „Įkelti paveikslėlį…“ – kliento eskizas, nuotrauka ar paveikslėlis (PNG, JPG, BMP, GIF) uždedamas ant varčios pusiau permatomas ir pritaikomas prie jos;
- „Tempti ir keisti dydį“ – fonas tempiamas pele, dydis keičiamas tempiant už kampo kvadratėlio (proporcijos išlieka, priešingas kampas vietoje) arba ratuku (Shift – smulkiau); Esc – baigti;
- „Kalibruoti pagal du taškus…“ – spustelėkite du paveikslėlio taškus ir įveskite tikrą atstumą tarp jų (pvz. durų plotį) – fonas tampa tikro mastelio;
- „Pritaikyti prie varčios“, permatomumas (matomumas 25 / 50 / 75 / 100 %), „Rodyti“, „Pašalinti foną“.

Ant fono braižomi elementai įprastai. Fonas – tik pagalba braižant: brėžiniuose ir pasiūlyme jo nėra. Projekte įrašomas kelias iki paveikslėlio ir jo vieta (perkėlus failą – fonas nerodomas).

**Dizainų katalogas.** Mygtukas „Katalogas“ braižymo lango juostoje:

- „Įrašyti dabartinį dizainą…“ – dizainas (konstrukcija, karkaso ir vidinės lentos, nuožulnumas, elementai) įrašomas į katalogą su pavadinimu;
- kortelėse – katalogo dizainai su miniatiūromis, rodančiomis, kaip dizainas atrodys **ant šių durų**;
- „Pritaikyti“ – dizainas pritaikomas kito dydžio durims (Ctrl+Z grąžina ankstesnį): elementai prie varčios kraštų (iki 200 mm) išlaiko atstumą iki krašto, vidurinė dalis ištempiama ar suspaudžiama, apvalūs ir pasukti elementai išlaiko dydį, o laukus tarp lentų užpildę stiklai ir filingai tiksliai užpildo naujus laukus (stiklajuostės išlieka); vidinės lentos perkeliamos proporcingai;
- „Pervadinti“, „Šalinti“, „Atidaryti aplanką“.

Katalogas – aplankas „Braizytojas/Dizainų katalogas“ vartotojo kataloge (failai *.dizainas); juos galima kopijuoti į kitą kompiuterį.

**Variantai.** Mygtukas „Variantai“:

- išsaugo dabartinį dizainą (kontūrą, konstrukciją, elementus, karkaso ir vidines lentas, nuožulnumą, lentų pločius, stiklajuostes) kaip variantą;
- „Palyginti variantus“ parodo juos šalia vienas kito su miniatiūromis;
- bet kurį variantą galima įkelti (Ctrl+Z grąžina ankstesnį), perrašyti, pervadinti ar pašalinti.

Variantai įrašomi projekto faile.

Kiekvienas elementas savybių skydelyje turi ir papildomas savybes:

| Savybė | Kur naudojama |
| --- | --- |
| Pavadinimas | Brėžinyje šalia numerio ir detalių sąraše („Stiklas 1 – Langelis“) |
| Kampas, ° | Pasukimas apie elemento centrą: braižymo lange, gamybos brėžinyje, užsakymo eskize, CNC DXF ir patikroje; detalių sąraše – pastaba „pasuktas N°“. Pasukto elemento dydis keičiamas laukais |
| Storis | Filingo ar stiklo storis detalių sąraše (0 – pagal konstrukciją) |
| Medžiaga | Medžiaga detalių sąraše (tuščia – pagal konstrukciją) |
| Spalva, kontūras | Elemento spalva ir kontūro storis braižymo lange |
| Užrakinta | Elementas pele nejudinamas, neištrinamas ir nepastumiamas klavišais; laukais keisti galima |

Savybės įrašomos projekto faile; seni projektai atsidaro be jų (numatytosios reikšmės).

### Patikra

Lango apačioje nuolat rodomas patikros rezultatas. Tikrinama, ar:

- kontūras tinka durims: kraštinės nesikerta, šonai vertikalūs ir pakankamai aukšti vyriams bei spynai (bent 1500 mm);
- dizaino elementai yra varčios kontūro viduje;
- išpjovos nepersidengia ir tarp jų lieka bent 40 mm medienos (atstumas matuojamas pagal tikrą formą – apvalią, pasuktą ar žiedą, ne pagal gabaritus);
- išpjovos nekerta spynos korpuso;
- grioveliai nekerta išpjovų ar įdėklų, o uždedami elementai (juostos, profiliai, rankenos) jų nedengia.

### CNC eksportas

**Eksportas → DXF frezavimui…** įrašo varčią 1:1, o koordinačių pradžia yra apatinis kairysis kampas. Sluoksniai:

- KONTURAS – varčios kontūras su tikrais lankais;
- ISPJOVOS – stiklų ir filingų išpjovos;
- FREZAVIMAS – griovelių ašys su frezos ir gylio užrašais, įdėklų kišenės su gyliu.

Pavyzdžiai:

- `pavyzdziai/laisvas-konturas.durys` – smailios gotikinės arkos durys;
- `pavyzdziai/dizainas-arka.durys` – apvalios arkos durys su dizainu.

### Vyrių padėtys

Vyriai nebūtinai išdėstomi tolygiai. Kiekvieno vyrio aukštis nurodomas braižymo lange:

- **Braižymo lange.** Vyrį galima tempti pele aukštyn ar žemyn. Šalia jo rodomas aukštis, o būsenos juostoje – atstumai iki gretimų vyrių.

Gamybos brėžinyje matmenys pateikiami grandine: nuo varčios apačios iki kiekvieno vyrio, toliau vyrio aukštis ir atstumas iki varčios viršaus. Tie patys aukščiai įrašomi ir užsakymo lape. Pakeitus vyrių skaičių, grįžtama prie tolygaus išdėstymo.

**Vyriai pridedami automatiškai,** kai jų reikia: kai varčios masė viršija vyrių apkrovą arba varčia aukštesnė nei 2400 mm (tada bent 3). Vyrių skaičius tik didinamas, ir tik tiek, kiek telpa su 200 mm tarpais. Jei vyriai nurodyti atskirai, naujas vyris įstatomas didžiausio tarpo viduryje. Apie pridėtą vyrį pranešama būsenos juostoje.

## Kainodara

Skirtuke **„Kainodara“** kaina skaičiuojama iš medžiagų ir darbo:

- **Kiekiai** imami iš detalių sąrašo ir medžiagų sąnaudų normų:
  - mediena, m³, su išeigos koeficientu;
  - varčios plokštė, filingai ir stiklas, m²;
  - dažai, impregnatorius ir gruntas, l;
  - tarpinė, m;
  - furnitūra pagal pasirinktus tipus;
  - CNC frezavimas (griovelių ir nestačiakampės varčios kontūro ilgis) ir išpjovos.
- **Darbas** skaičiuojamas valandomis pagal normas (stakta, varčia pagal konstrukciją, apvadai, apdaila, furnitūra). Arkinėms ir laisvo kontūro durims pridedama priemoka.
- **Kainynas** saugomas kiekviename projekte, todėl senų užsakymų kainos nepasikeičia. Jį galima redaguoti kairėje skirtuko pusėje, o mygtukas „Atstatyti numatytąsias kainas“ grąžina programos kainas.
- **Galutinė kaina:**
  1. savikaina;
  2. + antkainis;
  3. + montavimas ir pristatymas (jei įvesti);
  4. − nuolaida;
  5. + PVM (21 %, keičiamas).

**Komercinis pasiūlymas** klientui (kiekvieno lapo viršuje – įmonės logotipas, failas `src/main/resources/lt/duru/braizytojas/logotipas.png`; jį pakeitus ir perkūrus programą rodomas kitas logotipas): pozicijos su aprašymu, kiekiu ir kaina, nuolaida, PVM, galutinė suma, galiojimas ir terminas. Pasirinkimas **„Durų eskizas“** (saugomas projekte) nurodo, kur rodyti kiekvienos pozicijos durų eskizą su matmenimis: *prie pozicijos* (šalia aprašymo) arba *po viso komercinio pasiūlymo* (atskiruose lapuose po parašo, po 3 duris eilutėje). Savikaina ir pelnas matomi tik skirtuko santraukoje.

Eksportas: *Eksportuoti → PDF – komercinis pasiūlymas*. Iš komandinės eilutės: `--offer pasiulymas.pdf`.

## Eksportas ir spausdinimas

**Automatinės kopijos.** Kol projekte yra neišsaugotų pakeitimų, jų kopija kas 30 sekundžių įrašoma į naudotojo aplanką `Braizytojas\Automatines kopijos`; pats projekto failas nekeičiamas. Išsaugojus projektą ar tvarkingai uždarius programą kopija pašalinama. Jei programa užsidarė netikėtai (dingo elektra, strigo kompiuteris), kitą kartą paleidus siūloma darbą atkurti.

Failų pasirinkimo langai atsidaro paskutiniame naudotame aplanke – atskirai projektams, eksportui, ornamentams ir fono paveikslėliams (įsimenama ir uždarius programą). Kol aplankas neįsimintas – programos `pavyzdziai` (ornamentams ir fonui – `pavyzdziai/bandymai`).

| Formatas | Turinys |
| --- | --- |
| **PDF** | Visi trys lapai tikru dydžiu (A4: 1 lapas gulsčias, 2 ir 3 – statūs), vektorinis. Lietuviškoms raidėms įterpiamas sistemos šriftas (Arial arba DejaVu Sans). |
| **DXF** | Viso užsakymo durys viename faile: kiekviena pozicija – atskira eilutė su žyme ir kiekiu (pvz., „VD1 – 2 vnt.“), joje priekinis vaizdas, po juo pjūvis A–A (sulygiuotas su priekiniu vaizdu), o dešinėje – vertikalus pjūvis B–B per durų vidurį (siena virš angos, staktos viršus, varčia per visą aukštį su skersiniais ir filingais ar stiklu – griovelyje arba falce su stiklajuostėmis, slenkstis ir grindys; priekiniame vaizde – pjūvio B–B žymė). Mazgų B ir C, kitų lapų, rėmelio ir antraštės faile nėra. Vaizdai tikru dydžiu (1:1, mm), AutoCAD R12 formatu. Kiekvienas linijų tipas yra atskirame sluoksnyje: KONTURAS, PLONOS, NEMATOMOS, ASYS, MATMENYS, BRUKSNIUOTE, REMELIS, TEKSTAS. Koduotė – ANSI_1257. |
| **PNG** | Rodomas lapas (1, 2 arba 3), 200 dpi. |
| **SVG** | Rodomas lapas kaip vektorinis paveikslas: matmenys milimetrais, linijų storiai ir brūkšniai kaip spausdinant. Atidaromas naršyklėje, tinka maketavimo programoms. |
| **Word (.docx)** | Komercinis pasiūlymas taisomu Word dokumentu: tas pats turinys kaip PDF (logotipas, sertifikatai, šūkis, QR, data, numeris, įmonės pristatymas, pozicijos su durų eskizais, sumos, sąlygos, svetainės lapo apačioje). Meniu „Failas → Eksportuoti → Komercinis pasiūlymas (Word)…“. |
| **CSV** | Detalių sąrašas skaičiuoklei: skirtukas „;“, dešimtainis kablelis, UTF-8. |
| **Spausdinimas** | Visi lapai, kiekvienas savo orientacija. Lapas pritaikomas popieriaus dydžiui; tiksliam masteliui spausdinkite PDF failą 100 % masteliu. |

Jei brėžinyje yra klaidų, programa prieš eksportuodama ar spausdindama paklausia, ar tęsti.

Eksportuoti galima ir be lango (pvz., automatizavimui):

```bash
java -jar target/braizytojas.jar pavyzdziai/uzsakymas-3536.durys --pdf uzsakymas.pdf --csv detales.csv --png-order lapas1.png --png-summary suvestine.png
```

## Testai

```bash
mvnw.cmd test
```

184 JUnit testai tikrina:

- geometrijos skaičiavimą ir patikros taisykles, įskaitant furnitūros taisykles;
- detalių sąrašą ir braižymo įrankius (matmenis, brūkšniuotę, apkarpymą);
- ar lapai telpa įvairiems durų variantams;
- PDF, DXF, PNG ir CSV eksportą;
- užsakymą, jo failą ir užsakymo lapus;
- ar sutampa visi užsakymo 3536 lapo matmenys ir medžiagų kiekiai;
- projekto failo įrašymą ir įkėlimą;
- laisvo dizaino elementus (taip pat juostas, profilius, įdėklus, rankenas ir laisvą formą), jų taisykles, detalių sąrašą, kainą ir DXF frezavimui;
- dizaino variantų įrašymą projekte ir SVG eksportą;
- karkaso lentas pagal varčios kontūrą, vidines horizontalias ir vertikalias lentas, nusileidimą ir senų failų angą be montavimo tarpo;
- dizainų katalogą (įrašymas, pritaikymas kito dydžio durims), stiklajuostes, dekoratyvines stiklajuostes, slenkstį ir Word pasiūlymą;
- ornamentų importą iš DXF (linijos, lankai, polilinijos su lankais, apskritimai) ir SVG (kreivės, lankai, transformacijos);
- arkinių ir laisvo kontūro durų geometriją, lygiagrečius kontūrus, detales ir taisykles;
- atskiras vyrių padėtis, automatinį vyrių pridėjimą ir patikros pranešimų susiejimą su brėžinio vieta;
- kainodarą: sumas, antkainį, nuolaidą, PVM, kainyno įrašymą projekte ir pasiūlymo lapus su durų eskizais;
- langus šalia durų: įrašymą projekte, matmenų ribas, persidengimą, langų sekimą durų dydžiu, lapo išdėstymą su langais, langų detales, kainą ir patikrą, bendrus apvadus (be tarpų sandūrose, siūlės apvadas centruotas) ir pjūvius per langus; laisvo kontūro langus (normalizavimą, įrašymą, apvadus pagal kontūrą, detales kiekvienai kraštinei, patikrą ir persidengimą pagal kontūrą);
- dvivėres duris: varčių padėtis ir falcą, kiekvienos varčios dizainą, įrašymą, patikrą, detales, kainą, pjūvius ir lapus.

## Struktūra

| Paketas | Paskirtis |
| --- | --- |
| `model` | Užsakymas (`Order`), parametrai (`Param`), spaudo duomenys (`Info`), specifikacija ir apskaičiuojama geometrija |
| `check` | Techninių taisyklių patikra |
| `cutlist` | Detalių sąrašas ir užsakymo medžiagų suvestinė |
| `drawing` | Brėžinio primityvai, linijų tipai, braižymo įrankis (matmenys, brūkšniuotė, nuorodos, iškarpos) |
| `views` | Priekinis vaizdas, pjūvis A–A, mazgas B, furnitūros lapas, užsakymo lapai, komercinis pasiūlymas, lapų išdėstymas |
| `export` | Piešimas Java2D, PDF (Apache PDFBox), DXF, PNG, CSV ir spausdinimas |
| `price` | Kainodara: savikaina pagal medžiagas ir darbą, kliento kaina, PVM (`Pricing`) |
| `io` | Projekto failas `*.durys` |
| `ui` | Swing langas ir durų braižymo langas (`DoorDesigner`) |

Naujas skaitinis parametras pridedamas vienoje vietoje, `Param` sąraše: forma, failo formatas ir įvesties ribos sudaromi automatiškai.
