# Clés de signature

Android n'installe une mise à jour que si elle est signée par la même clé. Les clés sont dans les secrets GitHub, jamais dans le dépôt.

| Secret | Contenu |
| --- | --- |
| `DEBUG_KEYSTORE_BASE64` | Clé de l'app de test, en base64 |
| `RELEASE_KEYSTORE_BASE64` | Clé de publication, en base64 |
| `RELEASE_STORE_PASSWORD` | Mot de passe du fichier de clé |
| `RELEASE_KEY_ALIAS` | `kotokoto` |
| `RELEASE_KEY_PASSWORD` | Le même mot de passe |

## Créer la clé de publication

Sur un ordinateur avec Java :

```
keytool -genkeypair -keystore kotokoto.jks -alias kotokoto -keyalg RSA -keysize 4096 -validity 10000 -dname "CN=Kotokoto"
base64 -w0 kotokoto.jks > kotokoto.txt
```

Sur Mac, la deuxième ligne est `base64 -i kotokoto.jks -o kotokoto.txt`.

Sous Windows, dans PowerShell, la deuxième ligne devient :

```
[Convert]::ToBase64String([IO.File]::ReadAllBytes((Resolve-Path "kotokoto.jks").Path)) > kotokoto.txt
```

Si `keytool` affiche un avertissement sur le format JKS et propose de passer à PKCS12, on peut l'ignorer : la clé fonctionne telle quelle.

Coller le contenu de `kotokoto.txt` dans le secret `RELEASE_KEYSTORE_BASE64`, remplir les trois autres, puis supprimer `kotokoto.txt`.
Garder `kotokoto.jks` et son mot de passe dans un gestionnaire de mots de passe : une clé perdue oblige à désinstaller l'app, donc à perdre les recettes non exportées.
