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

## Užsakymo lapai ir medžiagų suvestinė

Sudaromi pagal įmonėje naudojamą užsakymo lapą:

- **Užsakymo lapai (A4, po dvi pozicijas):**
  - gamybos etapų žymų lentelė (priėmimo data, mechaninis cechas, apdailos baras, kaustymas, sandėlis, pagaminimo data);
  - užsakymo Nr., terminas, eskizas „Vaizdas iš varstymo pusės“ su matmenimis;
  - tipas, spalva, apvadų sujungimo kampai;
  - detalių lentelė (pavadinimas, profilis, ilgis, kiekis);
  - apifrezuotas varčios matmuo, filingas, tarpinės, furnitūra ir pastabos.
- **Medžiagų suvestinė:**
  - dažai (pagal spalvą), impregnatorius, gruntas ir tarpinės;
  - durų plotas ir dažomas plotas, medienos tūris pagal rūšį;
  - ruošinių suvestinė pagal pozicijas.

  Sąnaudų normos keičiamos skiltyje „Medžiagų sąnaudos“. Numatytosios (dažai 0,40 l/m², impregnatorius 0,085 l/m², gruntas 0,44 l/m², tarpinių atsarga 17 %, medienos išeiga 2,27) apskaičiuotos pagal užsakymą 3536, todėl jas verta patikrinti su daugiau užsakymų.

PDF eksportas ir spausdinimas apima visą užsakymą: užsakymo lapus, suvestinę ir kiekvienos pozicijos gamybos brėžinius.

### Pavyzdys: užsakymas 3536

[pavyzdziai/uzsakymas-3536.durys](pavyzdziai/uzsakymas-3536.durys) – šešios vidaus durys pagal tikrą užsakymo lapą.
Programa apskaičiuoja visus to lapo matmenis:

- staktos šonai (H − 60 + 12) ir viršus (W);
- užlaidinė varčia (W − 120 + 42 × H − 60 + 21 − 10);
- varčios šonai (+5 mm) ir skersiniai (su 82,5 mm spygliais);
- filingas (įleidimas 17,5 mm);
- apvadai 90° kampu su 47 ir 33 mm matoma staktos juosta.

Atitiktį tikrina testas `SampleOrderTest`. Failo formatas leidžia bendrus visoms pozicijoms parametrus rašyti `door.all.*` raktais.

## Ką sudaro brėžinys

**1 lapas (A3, gulsčias) – gamybos brėžinys**

- **Priekinis vaizdas.** Rodo staktą, apvadus su 45° sandūromis ir varčią su filingais arba stiklu. Nematomos briaunos braižomos brūkšnine linija.
- **Furnitūra ir žymės.** Pažymėti vyriai, rankena, cilindras ir spynos korpusas, varstymo trikampis ir pjūvio A–A žymė.
- **Priekinio vaizdo matmenys:** varčia, stakta, anga, vyrių padėtys ir rankenos aukštis.
- **Pjūvis A–A.** Projekcijoje sulygiuotas su priekiniu vaizdu. Perpjautos detalės užbrūkšniuotos: siena 45°, mediena 135°. Taip pat rodomas varstymo lankas ir laisvo praėjimo plotis.
- **Mazgas B** – staktos, išlaidos, apvadų ir varčios krašto pjūvis stambesniu masteliu su visais smulkiais matmenimis ir nuorodomis į detales.
- **Specifikacija, pastabos ir spaudas.** Spaude yra projektas, užsakovas, brėžinio Nr., apdaila, mastelis, lapas, „Braižė“ ir „Tikrino“.

Vaizdų mastelis (1:10–1:50) ir mazgo mastelis (1:1–1:10) parenkami automatiškai, kad viskas tilptų lape.

**2 lapas (A4, stačias) – detalių sąrašas.** Jame yra visos staktos dalys, išlaidos, varčia, filingai arba stiklas, apvadai ir furnitūra su kiekiais, galutiniais matmenimis, medžiaga ir pastabomis.

**3 lapas (A4, stačias) – furnitūros išdėstymas:**

- varčios kraštas vyrių pusėje su visų vyrių padėčių matmenų grandine;
- spynos ir rankenos zona stambiu masteliu: atstumas iki ašies, atstumas tarp rankenos ir cilindro, korpuso matmenys, skląstis ir sklendė;
- furnitūros specifikacija ir vyrių apkrovos patikra.

## Furnitūra

| Grupė | Pasirinkimai | Ką keičia |
| --- | --- | --- |
| Vyriai | Įsukami (cilindriniai), kortiniai (užlaidiniai), paslėpti (3D reguliuojami); skaičius, aukštis, padėtys | Brėžinio žymėjimą (paslėpti – brūkšnine linija), leistiną apkrovą, mažiausią varčios storį |
| Rankena | Ant rozetės, ant plokštelės, apvali rankenėlė; aukštis nuo grindų | Brėžinio žymėjimą, tikrinimą, ar rozetė ar plokštelė neužlips ant filingo ar stiklo |
| Spyna | Tik skląstis, su raktu (BB), cilindrinė (PZ), sanmazgo (WC), magnetinė; atstumas iki ašies, atstumas tarp ašių | Cilindrą, rakto angą ar WC fiksatorių brėžinyje; korpuso dydį; detalių sąrašą (pvz., cilindro ilgis pagal varčios storį, sklendės plokštelė) |

Tikrinama, ar:

- vyriai išlaiko apytikslę varčios masę;
- paslėptiems vyriams pakanka varčios storio;
- rėminėje ar įstiklintoje varčioje spynos korpusas telpa į statramstį;
- atstumas tarp rankenos ir cilindro yra standartinis pasirinktam spynos tipui (pvz., PZ – 72, 85, 90 mm).

## Durų braižymo langas: laisvas kontūras ir varčios dizainas

Mygtukas **„Braižyti duris…“** įrankių juostoje (arba **Ctrl+D**, meniu „Vaizdas“) atidaro atskirą langą per visą ekraną. Jame matomos visos durys: siena, stakta, apvadai, varčia ir furnitūra. Lange yra liniuotės (mm nuo angos kairiojo krašto ir grindų), tinklelis ir žymeklio koordinatės. Valdymas: pelės ratukas keičia mastelį, dešinysis arba vidurinis pelės mygtukas slenka vaizdą, **F** rodo visas duris, **Ctrl+Z** / **Ctrl+Y** atšaukia ir grąžina pakeitimus.

### 1. Durų kontūras

Durys nebūtinai stačiakampės: laisvai braižoma angos forma, o stakta, išlaida, varčia ir apvadai sudaromi lygiagrečiai jai.

- **Tempti taškus.** Kontūro taškus galima tempti. Apatiniai kampai (1 ir 2 taškai) keičia plotį į savo pusę, šonų viršai (3 ir paskutinis taškai) – savo šono aukštį ir plotį. Koordinatės ir liniuotė skaičiuojamos nuo durų vidurio. Kraštinės viduryje yra apskrita rankenėlė: ją tempiant kraštinė išlinksta lanku (rodomas ilgis ir spindulys).
- **Pridėti tašką.** Spustelėkite kraštinę, ir į ją įterpiamas taškas. **Šalinti tašką** pašalina spustelėtą tašką.
- **Tiesi / lenkta kraštinė.** Lanko pakilimą ir taško koordinates galima įvesti tiksliai savybių skydelyje.
- **Simetrija.** Kai ji įjungta, keičiama ir simetriška kontūro pusė.
- **Stačiakampė forma** grąžina įprastas duris.
- **Apribojimai.** Apačia (slenkstis) ir šonai prie grindų lieka vertikalūs, nes ant jų tvirtinami vyriai ir spyna. Kontūras negali būti platesnis už apačią.
- **Angos matmenys.** Angos plotis ir aukštis imami iš kontūro. Pakeitus juos parametrų formoje, kontūras proporcingai ištempiamas.

Laisvo kontūro varčia gaminama kaip plokštė. Jei pasirinkta rėminė konstrukcija, ji automatiškai pakeičiama į „Laisvas dizainas“.

Detalių sąraše kiekviena kontūro kraštinė pateikiama kaip atskira staktos, išlaidos ar apvado detalė. Nurodomas jos ilgis (lenktoms – išskleistas lanko ilgis, spindulys ir styga) ir galų pjūvio kampai. Vienodos detalės sujungiamos į vieną eilutę.

Paprasta apvali arka tebėra parametras „Arkos pakilimas“ (grupė „Anga“). Ji braižymo lange atidaroma kaip kontūras, kurį galima toliau keisti.

### 2. Varčios dizainas

Elementai braižomi tempiant pele ant varčios:

| Elementas | Formos |
| --- | --- |
| **Filingas** | stačiakampis (su kampų spinduliu), su arka |
| **Stiklas** | stačiakampis, su arka, apskritimas |
| **Frezuotas griovelis** | linija, rėmelis, apskritimas; nustatomi frezos plotis ir gylis |

Elementą galima tempti, keisti jo dydį už kampų ir tiksliai nustatyti savybių skydelyje (X, Y nuo varčios apatinio kairiojo kampo). Taip pat yra mygtukai: kopijuoti, veidrodiškai atspindėti, centruoti, šalinti. Rodyklės pastumia elementą (su Shift – 10 kartų toliau). Brūkšninė linija rodo 40 mm paraštę iki varčios krašto (ji seka ir lenktą kontūrą), o pilka zona – spynos korpusą.

### Patikra

Lango apačioje nuolat rodomas patikros rezultatas. Tikrinama, ar:

- kontūras tinka durims: kraštinės nesikerta, šonai vertikalūs ir pakankamai aukšti vyriams bei spynai (bent 1500 mm);
- dizaino elementai yra varčios kontūro viduje;
- išpjovos nepersidengia ir tarp jų lieka bent 40 mm medienos;
- išpjovos nekerta spynos korpuso;
- grioveliai nekerta išpjovų.

### CNC eksportas

**Eksportas → DXF frezavimui…** įrašo varčią 1:1, o koordinačių pradžia yra apatinis kairysis kampas. Sluoksniai:

- KONTURAS – varčios kontūras su tikrais lankais;
- ISPJOVOS – stiklų ir filingų išpjovos;
- FREZAVIMAS – griovelių ašys su frezos ir gylio užrašais.

Pavyzdžiai:

- `pavyzdziai/laisvas-konturas.durys` – smailios gotikinės arkos durys;
- `pavyzdziai/dizainas-arka.durys` – apvalios arkos durys su dizainu.

### Vyrių padėtys

Vyriai nebūtinai išdėstomi tolygiai. Kiekvieno vyrio aukštį galima nurodyti dviem būdais:

- **Parametrų formoje.** Grupėje „Furnitūra“ pažymėkite **„Kiekvienas vyris atskirai“** ir įrašykite aukščius, pvz. `250; 900; 1750`. Kiekviena reikšmė – atstumas nuo varčios apačios iki vyrio apačios, mm. Vyrių skaičius tampa įrašytų reikšmių skaičiumi (iki 6).
- **Braižymo lange.** Vyrį galima tempti pele aukštyn ar žemyn. Šalia jo rodomas aukštis, o būsenos juostoje – atstumai iki gretimų vyrių.

Gamybos brėžinyje matmenys pateikiami grandine: nuo varčios apačios iki kiekvieno vyrio, toliau vyrio aukštis ir atstumas iki varčios viršaus. Tie patys aukščiai įrašomi ir užsakymo lape. Pakeitus vyrių skaičių, grįžtama prie tolygaus išdėstymo.

## Eksportas ir spausdinimas

| Formatas | Turinys |
| --- | --- |
| **PDF** | Visi trys lapai tikru dydžiu (A3 ir A4), vektorinis. Lietuviškoms raidėms įterpiamas sistemos šriftas (Arial arba DejaVu Sans). |
| **DXF** | Priekinis vaizdas ir pjūvis A–A tikru dydžiu (1:1, mm), AutoCAD R12 formatu. Kiekvienas linijų tipas yra atskirame sluoksnyje: KONTURAS, PLONOS, NEMATOMOS, ASYS, MATMENYS, BRUKSNIUOTE, REMELIS, TEKSTAS. Koduotė – ANSI_1257. |
| **PNG** | Rodomas lapas (1, 2 arba 3), 200 dpi. |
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

89 JUnit testai tikrina:

- geometrijos skaičiavimą ir patikros taisykles, įskaitant furnitūros taisykles;
- detalių sąrašą ir braižymo įrankius (matmenis, brūkšniuotę, apkarpymą);
- ar lapai telpa įvairiems durų variantams;
- PDF, DXF, PNG ir CSV eksportą;
- užsakymą, jo failą ir užsakymo lapus;
- ar sutampa visi užsakymo 3536 lapo matmenys ir medžiagų kiekiai;
- projekto failo įrašymą ir įkėlimą;
- laisvo dizaino elementus, jų taisykles, detalių sąrašą ir DXF frezavimui;
- arkinių ir laisvo kontūro durų geometriją, lygiagrečius kontūrus, detales ir taisykles;
- atskiras vyrių padėtis.

## Struktūra

| Paketas | Paskirtis |
| --- | --- |
| `model` | Užsakymas (`Order`), parametrai (`Param`), spaudo duomenys (`Info`), specifikacija ir apskaičiuojama geometrija |
| `check` | Techninių taisyklių patikra |
| `cutlist` | Detalių sąrašas ir užsakymo medžiagų suvestinė |
| `drawing` | Brėžinio primityvai, linijų tipai, braižymo įrankis (matmenys, brūkšniuotė, nuorodos, iškarpos) |
| `views` | Priekinis vaizdas, pjūvis A–A, mazgas B, furnitūros lapas, užsakymo lapai ir lapų išdėstymas |
| `export` | Piešimas Java2D, PDF (Apache PDFBox), DXF, PNG, CSV ir spausdinimas |
| `io` | Projekto failas `*.durys` |
| `ui` | Swing langas ir durų braižymo langas (`DoorDesigner`) |

Naujas skaitinis parametras pridedamas vienoje vietoje, `Param` sąraše: forma, failo formatas ir įvesties ribos sudaromi automatiškai.
