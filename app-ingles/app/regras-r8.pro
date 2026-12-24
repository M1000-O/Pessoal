# O leitor de imagem do Google cria estas classes pelo nome. A regra que vem com ele não fala do
# construtor, e sem isto ele sai do app: a leitura da imagem para de funcionar só na versão final.
-keep class * implements com.google.firebase.components.ComponentRegistrar { <init>(); }
