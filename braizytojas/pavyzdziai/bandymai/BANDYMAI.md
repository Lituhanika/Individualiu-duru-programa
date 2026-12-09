# Ornamentų ir fono bandymai

Šiame aplanke – failai, su kuriais galima išbandyti braižymo lango mygtukus **„Ornamentas“** ir **„Fonas“**. Kiekviename bandyme nurodyta, ką daryti ir ką turi pamatyti.

Prieš pradedant:

1. Atidarykite programą ir sukurkite naują projektą (Failas → Naujas).
2. Spauskite **„Braižyti duris“**. Atsidarys braižymo langas.

Jei kas nors atrodo ne taip, kaip aprašyta, užsirašykite bandymo numerį ir ką matote.

---

## Ornamentai

Ornamentas įdedamas mygtuku **„Ornamentas“** braižymo lango juostoje. Jis tampa frezuojamu grioveliu (violetinė linija). Po kiekvieno bandymo ornamentą galima pašalinti klavišu **Delete** arba atšaukti **Ctrl+Z**.

### 1 bandymas – DXF garbanos (sujungimas)

Failas: `ornamentas-1-garbanos.dxf`

1. Spauskite **„Ornamentas“** ir pasirinkite failą.
2. Lango apačioje perskaitykite užrašą.

**Turi būti:**
- varčios viduryje – vazos formos raštas su rombu, apskritimu ir dviem lankais apačioje;
- užraše – **„5 linijų“**: dvi garbanos susijungė į vieną liniją, o rombas iš keturių atskirų linijų tapo vienu uždaru kontūru;
- užraše – **„(tikras)“**, nes DXF yra milimetrais ir raštas telpa į varčią: plotis apie 303 mm, aukštis apie 424 mm.

### 2 bandymas – DXF rėmelis tikro dydžio

Failas: `ornamentas-2-remelis-400x600.dxf`

1. Įdėkite failą kaip 1 bandyme.
2. Dešinėje, pasirinkto elemento savybėse, pažiūrėkite plotį ir aukštį.

**Turi būti:**
- du rėmeliai užapvalintais kampais ir elipsė viduryje;
- plotis **400**, aukštis **600** – tiksliai kaip faile;
- patikra lango apačioje be klaidų.

Toliau pabandykite:
- **tempti** ornamentą pele – jis juda;
- **tempti kampo kvadratėlį** – keičiasi dydis;
- **apskritimu virš elemento** pasukti, pvz. 15°;
- dešiniu spustelėjimu – **„Veidrodiškai“**: raštas atsispindi;
- savybėse pakeisti **frezos plotį** (pvz. 4 mm) – violetinė linija suplonėja.

### 2a bandymas – prisitraukimas prie kito objekto

1. Įdėkite **„Stiklą“** (mygtukas juostoje) kur nors varčios viršuje.
2. Įdėkite ornamentą (pvz. `ornamentas-2-remelis-400x600.dxf`) ir **tempkite jį už linijos** link stiklo.

**Turi būti:**
- kai ornamento kraštas ar vidurys priartėja prie stiklo krašto, lentos krašto ar varčios vidurio, jis **prisitraukia**, ir rodoma rausva punktyrinė kreipiamoji;
- laikant **Alt**, ornamentas tempiamas laisvai, be prisitraukimo;
- pasirinkite stiklą ir tempkite jo **kraštinės kvadratėlį** link ornamento – tempiamas kraštas taip pat prisitraukia;
- ornamentas prisitraukia ir prie **lentos krašto**, ir prie lentos **nuožulnumo vidinės linijos** (numatyta 30 mm nuo lentos). Jei lentai nuožulnumas išjungtas (dešiniu spustelėjimu ant lentos – „Su nuožulnumu prie užpildo“), lieka tik lentos kraštas.

Pastaba: failų langas pirmą kartą atsidaro šiame aplanke (`pavyzdziai\bandymai`), vėliau – ten, kur rinkotės paskutinį kartą.

### 3 bandymas – SVG gėlė (kreivės ir pasukimai)

Failas: `ornamentas-3-gele.svg`

**Turi būti:**
- gėlė su **8 žiedlapiais** aplink vidurį, stiebu, dviem lapais ir žemės lanku apačioje;
- užraše – **„13 linijų“**;
- gėlė sutalpinta į maždaug 60 % varčios (SVG neturi tikrų matmenų), užraše nėra „(tikras)“.

### 4 bandymas – SVG monograma

Failas: `ornamentas-4-monograma.svg`

**Turi būti:**
- du apskritimai (žiedas), raidė **V** su vingiuotomis linijomis ir mažas stačiakampis apačioje;
- raštas **neapverstas**: stačiakampis apačioje, V smaigaliu žemyn.

### 5 bandymas – kaip ornamentas patenka į gamybą

Su bet kuriuo įdėtu ornamentu:

1. Spauskite **„Baigti ir grįžti į projektą“**.
2. Atidarykite **detalių sąrašą**: eilutėje „Frezavimas – grioveliai“ turi būti bendras ilgis metrais.
3. **Failas → Eksportuoti → DXF frezavimui** ir atidarykite failą CAD programoje: ornamentas – FREZAVIMAS sluoksnyje, tikro dydžio.
4. Gamybos brėžinio priekiniame vaizde ornamentas nubraižytas ant varčios.
5. Išsaugokite projektą, uždarykite ir vėl atidarykite – ornamentas toje pačioje vietoje.

### 6 bandymas – ornamentas kataloge

1. Įdėkite ornamentą, spauskite **„Katalogas“** → **„Įrašyti dabartinį dizainą…“**, pavadinkite „Bandymas“.
2. Grįžę į projektą, pakeiskite angos plotį (pvz. 760) ir vėl atidarykite braižymo langą.
3. **„Katalogas“** → kortelėje „Bandymas“ – **„Pritaikyti“**.

**Turi būti:** ornamentas prisitaiko prie siauresnės varčios. Po bandymo „Bandymas“ galima pašalinti iš katalogo.

---

## Fonas (kliento eskizas)

Fonas įkeliamas mygtuku **„Fonas“**. Tai tik pagalba braižant: brėžiniuose ir pasiūlyme fono nėra.

### 7 bandymas – eskizas ir kalibravimas

Failas: `fonas-1-eskizas-arka.png` – kliento eskizas: durys su arkiniu stiklu ir dviem filingais, apačioje raudoni kryžiukai **860 mm** atstumu.

1. **„Fonas“ → „Įkelti paveikslėlį…“** ir pasirinkite failą.
   *Turi būti:* eskizas pusiau permatomas ant varčios, sutalpintas į ją, aplink jį oranžinis punktyrinis rėmelis.
2. **„Fonas“ → „Kalibruoti pagal du taškus…“**.
   *Turi būti:* žymeklis tampa kryželiu, per pelę eina ploni raudoni kreipiamieji. Staktos kampų žymės nerodomos ir nepasirenkamos, todėl netrukdo spausti ant kryžiukų durų kampuose. Kad pataikytumėte tiksliau, priartinkite vaizdą ratuku. **Esc** atšaukia kalibravimą.
3. Spustelėkite **kairiojo raudono kryžiuko centrą**: atsiras raudonas kryžiukas.
4. Spustelėkite **dešiniojo raudono kryžiuko centrą** ir įveskite **860**.
   *Turi būti:* eskizas ištempiamas taip, kad jo durų plotis lygus 860 mm. Lango apačioje parašyta „Fonas sukalibruotas: … → 860 mm“.
5. **„Fonas“ → „Tempti ir keisti dydį“**. Eskizo kampuose atsiranda **oranžiniai kvadratėliai**:
   - tempiant **už vidurio** – eskizas perkeliamas, kad jo durų kraštas sutaptų su varčios kraštu;
   - tempiant **už kampo** – keičiamas dydis: proporcijos išlieka, priešingas kampas lieka vietoje, ant kampo žymeklis tampa įstriža rodykle;
   - **ratukas** taip pat keičia eskizo dydį (su Shift – smulkiau), ne vaizdo mastelį.
6. Spauskite **Esc** arba vėl **„Fonas“ → „Tempti ir keisti dydį“**, kad išjungtumėte.
7. Ant eskizo nubraižykite elementus, sekdami jo linijas:
   - **„Stiklas“ su arka** – ant mėlyno arkinio stiklo;
   - du **„Filingus“** – ant rudų stačiakampių.
8. **„Fonas“ → „Permatomumas“** – išbandykite 25 %, 50 %, 75 % ir 100 % (100 % – visiškai nepermatomas).
9. **„Fonas“ → „Rodyti“** – fonas pasislepia, o elementai lieka.

### 8 bandymas – nuotrauka su matuokle

Failas: `fonas-2-nuotrauka.jpg` – durys su šešiais stačiakampiais, ant grindų geltona matuoklė **1000 mm** su padalomis kas 100 mm.

1. Įkelkite failą kaip 7 bandyme.
2. Kalibruokite: spustelėkite **matuoklės kairį galą**, tada **dešinį galą** ir įveskite **1000**.
3. Pažiūrėkite, ar nuotraukos durų plotis atitinka varčią. Jei ne, pataisykite tempdami.

**Turi būti:** po kalibravimo nuotraukos durys maždaug 840 mm pločio, tai yra panašios į varčią.

### 9 bandymas – fonas projekte

1. Su įkeltu fonu išsaugokite projektą, uždarykite ir vėl atidarykite. Atidarykite braižymo langą.
   **Turi būti:** fonas toje pačioje vietoje, to paties dydžio ir permatomumo.
2. **„Fonas“ → „Pašalinti foną“**. **Turi būti:** fonas dingsta, elementai lieka.
3. Patikrinkite **gamybos brėžinį** ir **pasiūlymą**: fono juose nėra niekada.

> Projekte įrašomas **kelias** iki paveikslėlio. Jei paveikslėlį perkelsite ar pervadinsite, atidarius projektą fonas nebus rodomas, o lango apačioje bus parašyta „Fono paveikslėlis nerastas“. Tokiu atveju įkelkite jį iš naujo.

---

## Automatinis patikrinimas

Šių failų nuskaitymą programa tikrina ir automatiškai: testas `SampleFilesTest` patikrina linijų skaičių, tikrą DXF dydį ir paveikslėlių atidarymą. Jis paleidžiamas kartu su kitais testais (`mvnw test` arba `pakuoti.bat`).
