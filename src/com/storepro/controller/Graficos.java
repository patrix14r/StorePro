package com.storepro.controller;

import javafx.beans.binding.Bindings;
import javafx.geometry.Pos;
import javafx.scene.Group;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.shape.Arc;
import javafx.scene.shape.ArcType;
import javafx.scene.shape.Circle;
import javafx.scene.shape.StrokeLineCap;
import javafx.util.Duration;

import java.util.List;

/**
 * Gráficos ligeros del panel principal dibujados con nodos JavaFX.
 * <p>
 * No usan colores en código: cada pieza lleva una clase CSS ({@code grafico-barra},
 * {@code dona-*}) y toma sus colores de los tokens del tema, por eso cambian al
 * alternar entre modo claro y oscuro sin redibujarse.
 * <p>
 * Paleta azul eléctrico: las barras pasadas usan {@code -sp-bar} (azul vivo, no un lavado
 * apagado) y la del periodo actual {@code -sp-bar-activa} ({@code #0A66FF} en claro,
 * {@code #60A5FA} en oscuro), cada una con su variante {@code -hover}. En la dona,
 * Disponible va en el acento, Stock bajo en morado-magenta {@code -sp-stock-bajo}
 * ({@code #A855F7} en claro, {@code #D946EF} en oscuro) y Agotado en rojo vivo.
 */
final class Graficos {

    private static final double ALTURA_MINIMA_BARRA = 6;
    private static final double ANCHO_MAXIMO_BARRA = 40;
    private static final double SEPARACION_DONA_GRADOS = 3;

    private Graficos() {
    }

    /** Una columna del gráfico de barras. {@code detalle} se muestra como tooltip. */
    record Barra(String etiqueta, double valor, String detalle, boolean destacada) {
    }

    /** Un tramo del gráfico de dona; {@code claseCss} define su color. */
    record Segmento(double valor, String claseCss) {
    }

    /**
     * Dibuja barras verticales redondeadas, proporcionales al valor máximo de la serie.
     * Todas las columnas miden lo mismo (aunque solo algunas lleven etiqueta) y la
     * etiqueta puede desbordar su columna centrada, así entran hasta 31 barras.
     * Una etiqueta vacía no se muestra.
     */
    static void dibujarBarras(HBox contenedor, List<Barra> barras) {
        contenedor.getChildren().clear();
        double maximo = barras.stream().mapToDouble(Barra::valor).max().orElse(0);

        for (Barra b : barras) {
            double proporcion = maximo <= 0 ? 0 : b.valor() / maximo;

            Region barra = new Region();
            barra.getStyleClass().add("grafico-barra");
            if (b.destacada()) {
                barra.getStyleClass().add("grafico-barra-activa");
            }
            barra.setMinHeight(ALTURA_MINIMA_BARRA);
            barra.setMinWidth(0);
            barra.setMaxWidth(ANCHO_MAXIMO_BARRA);

            StackPane area = new StackPane(barra);
            area.setAlignment(Pos.BOTTOM_CENTER);
            area.setMinHeight(0);
            area.setPrefHeight(0);
            area.setMinWidth(0);
            barra.maxHeightProperty().bind(
                    Bindings.max(ALTURA_MINIMA_BARRA, area.heightProperty().multiply(proporcion)));

            Label eje = new Label(b.etiqueta());
            eje.getStyleClass().add(b.destacada() ? "grafico-eje-activo" : "grafico-eje");
            eje.setMinWidth(Region.USE_PREF_SIZE);

            VBox columna = new VBox(8, area, eje);
            columna.getStyleClass().add("grafico-columna");
            columna.setAlignment(Pos.BOTTOM_CENTER);
            columna.setMinWidth(0);
            columna.setPrefWidth(0);
            columna.setMaxWidth(Double.MAX_VALUE);
            VBox.setVgrow(area, Priority.ALWAYS);
            HBox.setHgrow(columna, Priority.ALWAYS);
            Tooltip tip = new Tooltip(b.detalle());
            tip.setShowDelay(Duration.millis(150));
            Tooltip.install(columna, tip);

            contenedor.getChildren().add(columna);
        }
    }

    /** Construye una dona con un nodo opcional al centro (por ejemplo, el total). */
    static Node dona(List<Segmento> segmentos, double radio, double grosor, Node centro) {
        Circle pista = new Circle(radio);
        pista.getStyleClass().add("dona-pista");
        pista.setStrokeWidth(grosor);

        Group grupo = new Group(pista);
        double total = segmentos.stream().mapToDouble(Segmento::valor).sum();
        long visibles = segmentos.stream().filter(s -> s.valor() > 0).count();
        double separacion = visibles > 1 ? SEPARACION_DONA_GRADOS : 0;

        double inicio = 90;
        if (total > 0) {
            for (Segmento s : segmentos) {
                if (s.valor() <= 0) {
                    continue;
                }
                double grados = 360 * s.valor() / total;
                Arc arco = new Arc(0, 0, radio, radio, inicio - separacion / 2,
                        -Math.max(grados - separacion, 0.5));
                arco.setType(ArcType.OPEN);
                arco.setStrokeWidth(grosor);
                arco.setStrokeLineCap(StrokeLineCap.BUTT);
                arco.getStyleClass().addAll("dona-segmento", s.claseCss());
                grupo.getChildren().add(arco);
                inicio -= grados;
            }
        }

        StackPane pila = new StackPane(grupo);
        if (centro != null) {
            pila.getChildren().add(centro);
        }
        return pila;
    }
}
