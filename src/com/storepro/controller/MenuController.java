package com.storepro.controller;

import com.storepro.model.Usuario;
import com.storepro.util.AlertaUtil;
import com.storepro.util.SesionUsuario;
import com.storepro.util.VistaUtil;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.StackPane;
import javafx.stage.Stage;

import java.io.IOException;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;

/**
 * Shell del dashboard: sidebar de navegación + contenedor central dinámico.
 * Las vistas se cargan bajo demanda, se cachean y se refrescan al mostrarse.
 */
public class MenuController {

    /** Vistas disponibles y si requieren rol Administrador. */
    enum Vista {
        INICIO("inicio.fxml", "Panel principal", "Resumen del negocio en tiempo real", true),
        INVENTARIO("inventario.fxml", "Inventario", "Catálogo de productos y existencias", false),
        CAJA("caja.fxml", "Caja", "Registro de ventas y cobro", false),
        COMPRAS("compras.fxml", "Compras", "Ingreso de mercadería por proveedor", true),
        MANTENIMIENTO("mantenimiento.fxml", "Mantenimiento", "Edición de productos e historial de ventas", true),
        EMPLEADOS("empleados.fxml", "Empleados", "Gestión de usuarios y roles", true);

        final String fxml;
        final String titulo;
        final String subtitulo;
        final boolean soloAdmin;

        Vista(String fxml, String titulo, String subtitulo, boolean soloAdmin) {
            this.fxml = fxml;
            this.titulo = titulo;
            this.subtitulo = subtitulo;
            this.soloAdmin = soloAdmin;
        }
    }

    @FXML private Button btnInicio;
    @FXML private Button btnInventario;
    @FXML private Button btnCaja;
    @FXML private Button btnCompras;
    @FXML private Button btnMantenimiento;
    @FXML private Button btnEmpleados;
    @FXML private Label lblSeccionAdmin;

    @FXML private Label lblAvatar;
    @FXML private Label lblUsuario;
    @FXML private Label lblRol;

    @FXML private Label lblTituloVista;
    @FXML private Label lblSubtituloVista;
    @FXML private Label lblFecha;
    @FXML private StackPane contenedor;

    private final Map<Vista, Node> vistas = new EnumMap<>(Vista.class);
    private final Map<Vista, Object> controladores = new EnumMap<>(Vista.class);
    private final Map<Vista, Button> botones = new EnumMap<>(Vista.class);

    @FXML
    public void initialize() {
        botones.put(Vista.INICIO, btnInicio);
        botones.put(Vista.INVENTARIO, btnInventario);
        botones.put(Vista.CAJA, btnCaja);
        botones.put(Vista.COMPRAS, btnCompras);
        botones.put(Vista.MANTENIMIENTO, btnMantenimiento);
        botones.put(Vista.EMPLEADOS, btnEmpleados);

        Usuario u = SesionUsuario.requerir();
        lblUsuario.setText(u.getNombre());
        lblRol.setText(u.esAdmin() ? Usuario.ROL_ADMIN : Usuario.ROL_CAJERO);
        lblAvatar.setText(iniciales(u.getNombre()));
        lblFecha.setText(LocalDate.now().format(
                DateTimeFormatter.ofPattern("EEEE, d 'de' MMMM yyyy", Locale.forLanguageTag("es-PE"))));

        // Control de roles: el Cajero solo ve Inventario y Caja.
        boolean admin = u.esAdmin();
        for (Map.Entry<Vista, Button> e : botones.entrySet()) {
            boolean visible = admin || !e.getKey().soloAdmin;
            e.getValue().setVisible(visible);
            e.getValue().setManaged(visible);
        }
        lblSeccionAdmin.setVisible(admin);
        lblSeccionAdmin.setManaged(admin);

        navegar(admin ? Vista.INICIO : Vista.CAJA);
    }

    @FXML private void irInicio() { navegar(Vista.INICIO); }
    @FXML private void irInventario() { navegar(Vista.INVENTARIO); }
    @FXML private void irCaja() { navegar(Vista.CAJA); }
    @FXML private void irCompras() { navegar(Vista.COMPRAS); }
    @FXML private void irMantenimiento() { navegar(Vista.MANTENIMIENTO); }
    @FXML private void irEmpleados() { navegar(Vista.EMPLEADOS); }

    private void navegar(Vista vista) {
        if (vista.soloAdmin && !SesionUsuario.esAdmin()) {
            AlertaUtil.advertencia("Acceso restringido", "Su rol no tiene acceso a " + vista.titulo + ".");
            return;
        }
        try {
            Node nodo = vistas.get(vista);
            if (nodo == null) {
                FXMLLoader loader = VistaUtil.loader(vista.fxml);
                Parent root = loader.load();
                vistas.put(vista, root);
                controladores.put(vista, loader.getController());
                nodo = root;
            }
            if (controladores.get(vista) instanceof Refrescable r) {
                r.refrescar();
            }
            contenedor.getChildren().setAll(nodo);
            lblTituloVista.setText(vista.titulo);
            lblSubtituloVista.setText(vista.subtitulo);
            botones.forEach((v, b) -> b.getStyleClass().remove("nav-active"));
            botones.get(vista).getStyleClass().add("nav-active");
        } catch (IOException | RuntimeException e) {
            e.printStackTrace();
            AlertaUtil.error("Error de vista", "No se pudo cargar la vista " + vista.titulo + ":\n" + e.getMessage());
        }
    }

    @FXML
    private void cerrarSesion() {
        if (!AlertaUtil.confirmar("Cerrar sesión", "¿Desea cerrar la sesión actual?")) {
            return;
        }
        Stage stage = (Stage) contenedor.getScene().getWindow();
        SesionUsuario.cerrar();
        try {
            VistaUtil.mostrarLogin(stage);
        } catch (IOException e) {
            e.printStackTrace();
            AlertaUtil.error("Error", "No se pudo volver a la pantalla de acceso:\n" + e.getMessage());
        }
    }

    private static String iniciales(String nombre) {
        if (nombre == null || nombre.isBlank()) {
            return "?";
        }
        String[] partes = nombre.trim().split("\\s+");
        String ini = partes[0].substring(0, 1);
        if (partes.length > 1) {
            ini += partes[1].substring(0, 1);
        }
        return ini.toUpperCase();
    }
}
