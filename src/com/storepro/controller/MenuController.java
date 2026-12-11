package com.storepro.controller;

import com.storepro.model.Usuario;
import com.storepro.service.NegocioException;
import com.storepro.util.AlertaUtil;
import com.storepro.util.Plataforma;
import com.storepro.util.SesionUsuario;
import com.storepro.util.VistaUtil;
import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyCodeCombination;
import javafx.scene.input.KeyCombination;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.BorderPane;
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
 * También aloja el buscador rápido (Ctrl/⌘ + K), el selector de tema y la tarjeta
 * de perfil con el rol del usuario en sesión.
 */
public class MenuController {

    /** Vistas disponibles y si requieren rol Administrador. */
    enum Vista {
        INICIO("inicio.fxml", "Panel principal", "Resumen del negocio en tiempo real", true),
        INVENTARIO("inventario.fxml", "Inventario", "Catálogo de productos y existencias", false),
        CAJA("caja.fxml", "Caja", "Registro de ventas y cobro", false),
        COMPRAS("compras.fxml", "Compras", "Ingreso de mercadería por proveedor", true),
        PROVEEDORES("proveedores.fxml", "Proveedores", "Proveedores, su catálogo y precios referenciales", true),
        CLIENTES("clientes.fxml", "Clientes", "Personas (DNI) y empresas (RUC) que compran en la tienda", true),
        REPORTES("reportes.fxml", "Reportes", "Historial de ventas y cierre de caja", true),
        MANTENIMIENTO("mantenimiento.fxml", "Mantenimiento", "Productos y categorías", true),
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

    @FXML private BorderPane raiz;
    @FXML private TextField txtBuscarRapido;
    @FXML private Label lblAtajoBuscar;
    @FXML private ToggleButton tglClaro;
    @FXML private ToggleButton tglOscuro;

    @FXML private Button btnInicio;
    @FXML private Button btnInventario;
    @FXML private Button btnCaja;
    @FXML private Button btnCompras;
    @FXML private Button btnProveedores;
    @FXML private Button btnClientes;
    @FXML private Button btnReportes;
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
        botones.put(Vista.PROVEEDORES, btnProveedores);
        botones.put(Vista.CLIENTES, btnClientes);
        botones.put(Vista.REPORTES, btnReportes);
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

        configurarTema();
        configurarBuscador();
        // Foco inicial neutro; la vista que lo necesite (Caja) lo toma después.
        Platform.runLater(contenedor::requestFocus);

        navegar(admin ? Vista.INICIO : Vista.CAJA);
    }

    /** Selector Claro/Oscuro: siempre hay una opción marcada y el cambio es inmediato. */
    private void configurarTema() {
        Tema.aplicar(raiz);
        ToggleGroup grupo = new ToggleGroup();
        tglClaro.setToggleGroup(grupo);
        tglOscuro.setToggleGroup(grupo);
        grupo.selectToggle(Tema.esOscuro() ? tglOscuro : tglClaro);
        grupo.selectedToggleProperty().addListener((o, anterior, nuevo) -> {
            if (nuevo == null) {
                grupo.selectToggle(anterior);
                return;
            }
            Tema.establecer(nuevo == tglOscuro ? Tema.Modo.OSCURO : Tema.Modo.CLARO);
        });
        Tema.modoProperty().addListener((o, a, modo) ->
                grupo.selectToggle(modo == Tema.Modo.OSCURO ? tglOscuro : tglClaro));
    }

    /** Atajo global Ctrl+K (⌘K en macOS) para enfocar el buscador; Esc lo limpia. */
    private void configurarBuscador() {
        lblAtajoBuscar.setText(Plataforma.atajo("K"));
        txtBuscarRapido.addEventFilter(KeyEvent.KEY_PRESSED, e -> {
            if (e.getCode() == KeyCode.ESCAPE) {
                txtBuscarRapido.clear();
                contenedor.requestFocus();
            }
        });
        raiz.sceneProperty().addListener((o, anterior, escena) -> {
            if (escena != null) {
                escena.getAccelerators().put(new KeyCodeCombination(KeyCode.K, KeyCombination.SHORTCUT_DOWN), () -> {
                    txtBuscarRapido.requestFocus();
                    txtBuscarRapido.selectAll();
                });
            }
        });
    }

    @FXML
    private void buscarRapido() {
        String texto = txtBuscarRapido.getText() == null ? "" : txtBuscarRapido.getText().trim();
        if (navegar(Vista.INVENTARIO) && controladores.get(Vista.INVENTARIO) instanceof InventarioController inv) {
            inv.buscar(texto);
        }
        txtBuscarRapido.clear();
    }

    @FXML private void irInicio() { navegar(Vista.INICIO); }
    @FXML private void irInventario() { navegar(Vista.INVENTARIO); }
    @FXML private void irCaja() { navegar(Vista.CAJA); }
    @FXML private void irCompras() { navegar(Vista.COMPRAS); }
    @FXML private void irProveedores() { navegar(Vista.PROVEEDORES); }
    @FXML private void irClientes() { navegar(Vista.CLIENTES); }
    @FXML private void irReportes() { navegar(Vista.REPORTES); }
    @FXML private void irMantenimiento() { navegar(Vista.MANTENIMIENTO); }
    @FXML private void irEmpleados() { navegar(Vista.EMPLEADOS); }

    /** Muestra la vista indicada; devuelve {@code false} si el rol no tiene acceso o falló la carga. */
    private boolean navegar(Vista vista) {
        if (vista.soloAdmin && !SesionUsuario.esAdmin()) {
            AlertaUtil.advertencia("Acceso restringido", "Su rol no tiene acceso a " + vista.titulo + ".");
            return false;
        }
        try {
            Node nodo = vistas.get(vista);
            if (nodo == null) {
                FXMLLoader loader = VistaUtil.loader(vista.fxml);
                Parent root = loader.load();
                vistas.put(vista, root);
                Object controlador = loader.getController();
                controladores.put(vista, controlador);
                if (controlador instanceof InicioController inicio) {
                    inicio.setAccesos(() -> navegar(Vista.COMPRAS), () -> navegar(Vista.INVENTARIO));
                }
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
            return true;
        } catch (IOException | RuntimeException e) {
            e.printStackTrace();
            AlertaUtil.error("Error de vista", "No se pudo abrir " + vista.titulo + ".\n"
                    + (e instanceof NegocioException ? e.getMessage()
                    : "Vuelva a intentarlo; si el problema sigue, reinicie StorePro."));
            return false;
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
            AlertaUtil.error("Error", "No se pudo volver a la pantalla de acceso. Cierre StorePro y vuelva a abrirlo.");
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
        return ini.toUpperCase(Locale.ROOT);
    }
}
