# Individualių durų projektavimo ir parametrų parinkimo programa (alfa 0.2)

Naršyklėje veikianti programa: parenkami durų parametrai pagal angą ir sienos storį,
rodomas 2D brėžinys (priekinis vaizdas ir planas, eksportuojamas į DXF) ir 3D peržiūra, skaičiuojama komplekto kaina
(varčia + stakta pagal reguliavimo intervalą + priemokos), projektai saugomi
duomenų bazėje ir eksportuojami į PDF.

## Paleidimas

Reikia Node.js 22.13 ar naujesnės versijos (naudojamas įtaisytas `node:sqlite`).

```bash
npm install
npm run dev
```

Atidarykite http://localhost:5173. API veikia http://localhost:3001/api.
Duomenų bazė sukuriama automatiškai faile `server/data/duru.db` ir užpildoma pavyzdiniu katalogu.

## Naudotojai ir rolės

| Rolė | Teisės |
| --- | --- |
| Neprisijungęs lankytojas | Projektuoja duris, mato brėžinį ir kainą, eksportuoja PDF |
| Klientas | Tą patį, be to, išsaugo, atidaro ir trina **savo** projektus. Užsiregistruoja pats |
| Vadybininkas | Mato ir tvarko **visus** projektus |
| Administratorius | Tvarko katalogą (modelius, apdailas, dydžius, staktos intervalus, rankenas, parinktis, kainas ir priemokas) ir naudotojus |

Pirmą kartą paleidus sukuriamas administratorius **`admin`** su slaptažodžiu **`admin12345`**
(arba su aplinkos kintamojo `ADMIN_PASSWORD` reikšme). Prisijungę pakeiskite slaptažodį skiltyje „Naudotojai“.
Vadybininkų paskyras kuria administratorius.

Slaptažodžiai saugomi tik kaip `scrypt` maiša su atsitiktine druska (NFR5), sesijos raktai galioja 7 dienas.

## Kitos komandos

| Komanda | Paskirtis |
| --- | --- |
| `npm test` | Vienetų ir API testai (Vitest) |
| `npm run typecheck` | TypeScript tipų tikrinimas visuose paketuose |
| `npm run build` | Sąsajos gamybinis paketas |

## Struktūra

| Aplankas | Paskirtis |
| --- | --- |
| `shared/` | Dalykinė logika, bendra sąsajai ir serveriui: tipai, katalogas, parametrų parinkimas, tikrinimas, kainos skaičiavimas, testai |
| `server/` | Express REST API ir SQLite duomenų bazė |
| `client/` | React + TypeScript sąsaja, SVG brėžinys, Three.js 3D peržiūra, PDF ir DXF eksportas |
| `braizytojas/` | Atskira Java (Swing) braižytojo programa gamybos brėžiniams – žr. [braizytojas/README.md](braizytojas/README.md) |

## Reikalavimų įgyvendinimas

| Reikalavimas | Būsena |
| --- | --- |
| FR1–FR13 | Įgyvendinta (visi funkciniai reikalavimai) |
| FR13 (DXF eksportas) | Įgyvendinta: AutoCAD R12 DXF, mm, sluoksniai STAKTA, VARCIA, FURNITURA, SIENA, ANGA, VARSTYMAS, MATMENYS, TEKSTAS; koduotė ANSI_1257 |
| FR12 (3D peržiūra) | Įgyvendinta: Three.js, sukama pele, varčia atidaroma slankikliu; modelio sudėtis skaičiuojama `shared/src/model3d.ts` ir padengta testais |
| NFR1, NFR2, NFR6 | Įgyvendinta (kaina skaičiuojama `shared/` pakete ir padengta testais) |
| NFR3, NFR4 | Tikrinama rankiniu testavimu |
| NFR5 | Įgyvendinta (rolės, `scrypt` slaptažodžių maiša) |

## Alfa versijos apribojimai

- Tik vienvėrės varstomosios durys.
- 3D peržiūrai reikia WebGL palaikymo naršyklėje (visos naujausios Chrome, Edge ir Firefox jį turi).
- Duomenų bazė – SQLite (kursinio darbo 7 lentelėje numatyta PostgreSQL), nes jai nereikia atskiro serverio.
- Brėžinyje specialiai vaizduojamos tik pradinio katalogo parinktys (trečias vyris, ventiliacinė anga, slenkstis, magnetinė spyna).
  Naujos administratoriaus pridėtos parinktys įtraukiamos į kainą, bet brėžinyje nerodomos.
- Katalogo kainos ir matmenys yra pavyzdiniai.
