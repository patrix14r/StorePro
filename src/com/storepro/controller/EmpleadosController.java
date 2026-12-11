package com.storepro.controller;

import com.storepro.model.Usuario;
import com.storepro.service.NegocioException;
import com.storepro.service.UsuarioService;
import com.storepro.util.AlertaUtil;
import com.storepro.util.SesionUsuario;
import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.control.cell.PropertyValueFactory;

/**
 * Gestión de empleados. La protección de cuentas críticas (Admin principal y
 * usuario en sesión) se aplica aquí (botones deshabilitados) y en
 * {@link UsuarioService} (regla de negocio).
 */
public class EmpleadosController implements Refrescable {

    @FXML private TableView<Usuario> tablaUsuarios;
    @FXML private TableColumn<Usuario, Integer> colId;
    @FXML private TableColumn<Usuario, String> colUsername;
    @FXML private TableColumn<Usuario, String> colNombre;
    @FXML private TableColumn<Usuario, String> colRol;

    @FXML private Label lblModo;
    @FXML private TextField txtIdUsuario;
    @FXML private TextField txtUsername;
    @FXML private PasswordField txtPassword;
    @FXML private TextField txtNombre;
    @FXML private ComboBox<String> cbxRol;
    @FXML private Label lblProteccion;

    @FXML private Button btnRegistrar;
    @FXML private Button btnActualizar;
    @FXML private Button btnEliminar;

    private final UsuarioService usuarioService = new UsuarioService();

    @FXML
    public void initialize() {
        colId.setCellValueFactory(new PropertyValueFactory<>("idUsuario"));
        colUsername.setCellValueFactory(new PropertyValueFactory<>("username"));
        colNombre.setCellValueFactory(new PropertyValueFactory<>("nombre"));
        colRol.setCellValueFactory(new PropertyValueFactory<>("rol"));

        cbxRol.setItems(FXCollections.observableArrayList(Usuario.ROL_ADMIN, Usuario.ROL_CAJERO));
        tablaUsuarios.getSelectionModel().selectedItemProperty().addListener((o, a, u) -> cargar(u));
        nuevo();
    }

    @Override
    public void refrescar() {
        try {
            tablaUsuarios.setItems(FXCollections.observableArrayList(usuarioService.listar()));
        } catch (NegocioException e) {
            AlertaUtil.error("Empleados", e.getMessage());
        }
        nuevo();
    }

    @FXML
    private void nuevo() {
        tablaUsuarios.getSelectionModel().clearSelection();
        txtIdUsuario.clear();
        txtUsername.clear();
        txtPassword.clear();
        txtNombre.clear();
        cbxRol.setValue(Usuario.ROL_CAJERO);
        cbxRol.setDisable(false);
        bloquearEdicion(false);
        txtPassword.setPromptText("Mínimo " + UsuarioService.LONGITUD_MINIMA_CLAVE + " caracteres");
        lblModo.setText("Nuevo empleado");
        lblProteccion.setText("");
        btnRegistrar.setDisable(false);
        btnActualizar.setDisable(true);
        btnEliminar.setDisable(true);
        txtUsername.requestFocus();
    }

    @FXML
    private void registrarEmpleado() {
        try {
            usuarioService.registrar(txtUsername.getText(), txtPassword.getText(), txtNombre.getText(),
                    cbxRol.getValue());
            AlertaUtil.info("Empleado registrado", "El empleado se registró correctamente.");
            refrescar();
        } catch (NegocioException e) {
            AlertaUtil.advertencia("No se puede registrar", e.getMessage());
        }
    }

    @FXML
    private void modificarEmpleado() {
        Usuario sel = tablaUsuarios.getSelectionModel().getSelectedItem();
        if (sel == null) {
            AlertaUtil.advertencia("Sin selección", "Seleccione un empleado de la lista.");
            return;
        }
        try {
            usuarioService.actualizar(sel.getIdUsuario(), txtUsername.getText(), txtPassword.getText(),
                    txtNombre.getText(), cbxRol.getValue());
            AlertaUtil.info("Empleado actualizado", "Los datos se actualizaron correctamente.");
            refrescar();
        } catch (NegocioException e) {
            AlertaUtil.advertencia("No se puede actualizar", e.getMessage());
        }
    }

    @FXML
    private void eliminarEmpleado() {
        Usuario sel = tablaUsuarios.getSelectionModel().getSelectedItem();
        if (sel == null) {
            AlertaUtil.advertencia("Sin selección", "Seleccione un empleado de la lista.");
            return;
        }
        if (!AlertaUtil.confirmar("Eliminar empleado", "¿Eliminar a «" + sel.getNombre() + "» (ID "
                + sel.getIdUsuario() + ")?\nEsta acción no se puede deshacer.")) {
            return;
        }
        try {
            usuarioService.eliminar(sel.getIdUsuario());
            AlertaUtil.info("Empleado eliminado", "El empleado fue eliminado.");
            refrescar();
        } catch (NegocioException e) {
            AlertaUtil.error("No se puede eliminar", e.getMessage());
        }
    }

    private void cargar(Usuario u) {
        if (u == null) {
            return;
        }
        txtIdUsuario.setText(String.valueOf(u.getIdUsuario()));
        txtUsername.setText(u.getUsername());
        txtNombre.setText(u.getNombre());
        txtPassword.clear();
        txtPassword.setPromptText("Dejar vacío para conservar la actual");
        cbxRol.setValue(u.esAdmin() ? Usuario.ROL_ADMIN : Usuario.ROL_CAJERO);
        lblModo.setText("Editando empleado #" + u.getIdUsuario());
        btnRegistrar.setDisable(true);
        btnActualizar.setDisable(false);

        boolean esPrincipal = u.esAdminPrincipal();
        boolean esSesion = u.getIdUsuario() == SesionUsuario.idUsuario();
        boolean modificable = UsuarioService.esModificablePor(u.getIdUsuario(), SesionUsuario.idUsuario());
        btnEliminar.setDisable(!UsuarioService.esEliminable(u.getIdUsuario()));
        cbxRol.setDisable(esPrincipal || esSesion);
        bloquearEdicion(!modificable);
        btnActualizar.setDisable(!modificable);
        if (!modificable) {
            lblProteccion.setText("Cuenta protegida: solo el propio Administrador principal puede modificar "
                    + "su usuario, nombre o contraseña.");
        } else if (esPrincipal) {
            lblProteccion.setText("Cuenta protegida: Administrador principal (no se puede eliminar ni cambiar de rol).");
        } else if (esSesion) {
            lblProteccion.setText("Es su cuenta con sesión activa: no puede eliminarla ni cambiar su rol.");
        } else {
            lblProteccion.setText("");
        }
    }

    /** Campos de solo lectura cuando la cuenta seleccionada está protegida. */
    private void bloquearEdicion(boolean bloquear) {
        txtUsername.setDisable(bloquear);
        txtPassword.setDisable(bloquear);
        txtNombre.setDisable(bloquear);
    }
}
