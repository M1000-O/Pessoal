// Usa o tradutor do app no computador, para dar a opinião dele sobre cada palavra do dicionário.
//   java dados/motor/Traduzir.java BIBLIOTECA PASTA_DOS_MODELOS en|pt ENTRADA SAIDA [FIOS]
package com.inglesnatela.app.motor;

import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

public class Traduzir {
    static ByteBuffer abrir(String pasta, String nome) throws Exception {
        try (FileChannel canal = FileChannel.open(Path.of(pasta, nome))) {
            return canal.map(FileChannel.MapMode.READ_ONLY, 0, canal.size());
        }
    }

    public static void main(String[] a) throws Exception {
        System.load(Path.of(a[0]).toAbsolutePath().toString());
        boolean ingles = a[2].equals("en");
        int sentido = ingles ? 0 : 1;
        List<String> textos = Files.readAllLines(Path.of(a[3]));
        long motor = PonteNativa.criar(a.length > 5 ? Integer.parseInt(a[5]) : 4);
        PonteNativa.carregar(motor, sentido, abrir(a[1], (ingles ? "en-pt" : "pt-en") + ".modelo.bin"), abrir(a[1], "vocabulario.spm"));
        long inicio = System.nanoTime();
        try (var saida = Files.newBufferedWriter(Path.of(a[4]))) {
            for (int i = 0; i < textos.size(); i += 4000) {
                byte[][] parte = textos.subList(i, Math.min(i + 4000, textos.size())).stream().map(t -> t.getBytes(StandardCharsets.UTF_8)).toArray(byte[][]::new);
                for (byte[] t : PonteNativa.traduzir(motor, sentido, parte)) saida.write(new String(t, StandardCharsets.UTF_8).replace('\n', ' ') + "\n");
            }
        }
        System.err.printf("%d textos em %.0f s%n", textos.size(), (System.nanoTime() - inicio) / 1e9);
        PonteNativa.liberar(motor);
    }
}

class PonteNativa {
    static native long criar(int fios);
    static native void carregar(long motor, int sentido, ByteBuffer modelo, ByteBuffer vocabulario);
    static native byte[][] traduzir(long motor, int sentido, byte[][] textos);
    static native void liberar(long motor);
}
