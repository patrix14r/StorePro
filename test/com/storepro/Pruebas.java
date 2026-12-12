package com.storepro;

import java.nio.file.Files;
import java.nio.file.Path;

public final class Pruebas {
    public static void main(String[] args) throws Exception {
        Path tmp = Files.createTempDirectory(Path.of(args[0]), "rutas ñandú ");
        com.storepro.util.PruebasUtil.ejecutar(tmp);
        com.storepro.service.PruebasServicio.ejecutar();
        if (args.length > 1 && args[1].equals("bd")) {
            com.storepro.dao.PruebasBD.ejecutar();
        }
        System.exit(Prueba.resumen() == 0 ? 0 : 1);
    }
}
