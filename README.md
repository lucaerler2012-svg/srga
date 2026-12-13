# AutoTotem (Fabric, Client)

## Jar mit GitHub bauen
1. Neues Repository auf github.com erstellen und alle Dateien hochladen (inkl. Ordner `.github`).
2. Reiter **Actions** -> Workflow **Build** (startet automatisch, oder "Run workflow").
3. Nach dem Lauf unter **Artifacts** `autototem-jar` herunterladen und entpacken.
4. Die Datei `autototem-1.0.0.jar` (nicht `-sources`) in den `mods`-Ordner legen. Fabric Loader noetig.

Schlaegt der Build fehl: Versionen in `gradle.properties` mit https://fabricmc.net/develop abgleichen.
