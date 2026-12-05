# Restaurer une sauvegarde

1. Onglet **Réglages → Données → Importer une sauvegarde**.
2. Choisir le fichier `carnet-sante-AAAA-MM-JJ.zip` (ou un `donnees.json` seul).
3. L'import est additif : les prélèvements déjà présents (même empreinte SHA-256) sont ignorés,
   les journées Garmin sont mises à jour, les actes dentaires dédoublonnés sur dent + type + date.

Vérification après restauration : l'onglet Analyses doit afficher les mêmes dates et le même
nombre d'analyses, et Santé les mêmes journées.

Le CSV (`analyses-AAAA-MM-JJ.csv`, séparateur `;`, BOM UTF-8) s'ouvre directement dans Excel
pour transmettre les résultats à un médecin.
