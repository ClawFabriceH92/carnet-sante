# Carnet Santé

Application Android personnelle qui rassemble, sur le téléphone uniquement :

- les comptes rendus de biologie importés en PDF (lecture locale, aucun envoi) ;
- les données Garmin lues via Health Connect (pas, sommeil, FC, poids, masse grasse) ;
- les tendances par marqueur, les écarts à la norme du laboratoire et un IMC calculé ;
- le suivi dentaire (schéma FDI, actes, prochain contrôle) ;
- une sauvegarde exportable/importable (ZIP : JSON + PDF + CSV, avec les maux de tête
  inclus depuis la 1.4.4) et un CSV pour le médecin.

Verrouillage par code PIN ou empreinte, mise à jour automatique depuis les releases GitHub.

## Documents

- `docs/SPEC.md` : périmètre, décisions de cadrage, modèle de données, format des PDF gérés.
- `docs/RESTAURATION.md` : procédure de restauration d'une sauvegarde.

## Build

```bash
ANDROID_HOME=/opt/android-sdk ./gradlew testDebugUnitTest assembleRelease
```

Signature : variables `CARNET_KEYSTORE_B64`, `CARNET_KEYSTORE_PASSWORD`, `CARNET_KEY_ALIAS`,
`CARNET_KEY_PASSWORD` (voir `.github/workflows/build.yml`).
