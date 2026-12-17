# Regras do R8 para o Forja.
# Room, Compose, Navigation e AndroidX já trazem as regras de que precisam.
# Activity, receivers, widget e content providers são mantidos porque estão no AndroidManifest.

# Mantém nomes de arquivo e linhas nos erros, para dar para entender um travamento.
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile
