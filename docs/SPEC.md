# Carnet Santé : spécification

## Décisions de cadrage (validées le 04/12/2026)

| Sujet | Décision | Conséquence technique |
|---|---|---|
| Support | App Android locale | SQLite (Room) sur l'appareil, aucun serveur, aucun compte |
| Source Garmin | Health Connect (sens unique Garmin → Health Connect) | Permission de lecture seule, 8 types de données, agrégation par jour |
| PDF | Plusieurs laboratoires, PDF texte ou scannés | PDFBox d'abord, OCR ML Kit local seulement si aucune couche texte |
| Usage | Tendances par marqueur, seuils du labo, alertes visuelles | Séries chronologiques, bande de norme, valeur hors norme en corail |
| Périmètre v1 | Tout : PDF + Garmin + dentaire + IMC + export/import | Livré en 1.0.0 |
| Sécurité | PIN 4 à 6 chiffres + empreinte facultative | PBKDF2-HMAC-SHA256, 120 000 itérations, sel aléatoire ; verrouillage à la mise en arrière-plan |
| Export/import | ZIP (donnees.json + pdfs/ + analyses.csv + maux-de-tete.json) et CSV médecin | Import additif, dédoublonné par empreinte SHA-256 ; les maux de tête (crises, addictions, rechutes) sont dans l'archive depuis la 1.4.4 |
| Maux de tête | Module de l'app « Suivi des maux de tête » v1.2.0 fusionné | Base séparée `maux-de-tete.db`, écrans Saisir/Historique/Stats/Addictions/Export sous l'onglet Suivi ; restauration JSON pour reprendre les données de l'ancienne app |
| Mise à jour | Mécanisme repris de Notes de frais | release `latest` + `version.json`, téléchargement Wi-Fi, installation via FileProvider |

## Données Garmin lues (Health Connect)

Pas, distance, calories totales, étages, fréquence cardiaque (minimum quotidien retenu comme
proxy de la FC de repos), sessions de sommeil (rattachées au jour du réveil), poids, masse grasse.
Ne sont **pas** disponibles via Health Connect : VO2max, Body Battery, stress, HRV status,
training readiness. Ces métriques exigeraient l'export Garmin Connect ou l'API non officielle.

## Modèle de données

- `prelevements(id, date, labo, fichier, sha256, importeLe)`
- `resultats(id, prelevementId, code, nom, valeur, unite, refMin, refMax)` : `horsNorme` est calculé
- `quotidien(date, pas, distanceM, calories, fcRepos, sommeilMin, poidsKg, masseGrasse, etages, synchroLe)`
- `dents(id, dent, type, date, note, prochainControle)` avec numérotation FDI

Analyses dérivées, jamais lues dans un PDF :
- `HOMA` = glycémie (mmol/L) × insuline (µUI/mL) / 22,5
- `NONHDL` = cholestérol total − HDL

## Parseur de comptes rendus

Déterministe, sans modèle de langage :

1. normalisation (minuscules, sans accents, espaces compactés) ;
2. recherche d'un alias d'analyse avec bornes de mot (le plus long d'abord) ;
3. suppression des dates et des parenthèses (« (Hb) », « (25-OH) ») de la zone de valeurs ;
4. premier nombre = valeur, plage `min - max` sinon `min max`, bornes `<` et `>` gérées ;
5. unité reconnue dans une table (l'unité canonique de l'analyse tranche quand seule la casse diffère).

Le parseur est volontairement conservateur : une ligne sans valeur numérique (Négatif, Absence)
est ignorée. Un compte rendu dont moins de 3 analyses sont reconnues est refusé à l'import,
avec le nombre détecté.

## Limites assumées

- Un IMC ne distingue pas masse grasse et masse musculaire.
- Les normes affichées sont celles imprimées par le laboratoire, pas une norme universelle.
- Aucun écran ne produit de diagnostic ; l'app affiche des chiffres et des écarts.
- Health Connect doit être activé dans Garmin Connect pour que les données arrivent.
