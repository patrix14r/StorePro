package com.storepro.controller;

import com.storepro.model.Cliente;
import com.storepro.service.ClienteService;
import com.storepro.service.NegocioException;
import com.storepro.util.AlertaUtil;
import com.storepro.util.Validacion;
import com.storepro.util.ValidadorUI;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.collections.transformation.FilteredList;
import javafx.collections.transformation.SortedList;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.control.cell.PropertyValueFactory;

/**
 * Clientes (solo Administrador): listar, buscar, crear, editar y eliminar.
 * "Público General" (ID 1) queda bloqueado aquí, en {@link ClienteService} y en MySQL
 * (triggers); los clientes con ventas no se eliminan para no perder el historial.
 */
public class ClientesController implements Refrescable {

    @FXML private Label lblConteo;
    @FXML private TextField txtBuscar;
    @FXML private TableView<Cliente> tablaClientes;
    @FXML private TableColumn<Cliente, String> colTipo;
    @FXML private TableColumn<Cliente, String> colDocumento;
    @FXML private TableColumn<Cliente, String> colNombre;
    @FXML private TableColumn<Cliente, String> colTelefono;
    @FXML private TableColumn<Cliente, Integer> colVentas;

    @FXML private Label lblModo;
    @FXML private Label lblTipo;
    @FXML private TextField txtDocumento;
    @FXML private Label lblDocumento;
    @FXML private TextField txtNombre;
    @FXML private TextField txtTelefono;
    @FXML private Label lblProteccion;
    @FXML private Button btnEliminar;
    @FXML private Button btnGuardar;

    private final ClienteService clienteService = new ClienteService();
    private final ObservableList<Cliente> clientes = FXCollections.observableArrayList();
    private FilteredList<Cliente> filtrada;
    /** Cliente en edición; {@code null} en modo "Nuevo cliente". */
    private Cliente seleccionado;

    @FXML
    public void initialize() {
        colTipo.setCellValueFactory(c -> new ReadOnlyStringWrapper(
                c.getValue().esPublicoGeneral() ? "" : c.getValue().getTipoDocumento()));
        colDocumento.setCellValueFactory(new PropertyValueFactory<>("numDocumento"));
        colNombre.setCellValueFactory(new PropertyValueFactory<>("nombre"));
        colTelefono.setCellValueFactory(new PropertyValueFactory<>("telefono"));
        colVentas.setCellValueFactory(new PropertyValueFactory<>("cantidadVentas"));

        filtrada = new FilteredList<>(clientes, c -> true);
        SortedList<Cliente> ordenada = new SortedList<>(filtrada);
        ordenada.comparatorProperty().bind(tablaClientes.comparatorProperty());
        tablaClientes.setItems(ordenada);
        txtBuscar.textProperty().addListener((o, a, f) -> {
            filtrada.setPredicate(c -> c.coincide(f));
            actualizarConteo();
        });
        tablaClientes.getSelectionModel().selectedItemProperty().addListener((o, a, c) -> {
            if (c != null) {
                cargar(c);
            }
        });

        txtDocumento.setTextFormatter(ValidadorUI.documento());
        txtNombre.setTextFormatter(ValidadorUI.longitudMaxima(ClienteService.MAX_NOMBRE));
        txtTelefono.setTextFormatter(ValidadorUI.telefono());
        txtDocumento.textProperty().addListener((o, a, b) -> actualizarDocumento());
        txtTelefono.textProperty().addListener((o, a, b) -> actualizarDocumento());
        lblTipo.visibleProperty().bind(lblTipo.textProperty().isNotEmpty());
        nuevo();
    }

    @Override
    public void refrescar() {
        recargar(seleccionado == null ? 0 : seleccionado.getId());
    }

    private void recargar(int idCliente) {
        try {
            clientes.setAll(clienteService.listar());
            actualizarConteo();
            Cliente c = clientes.stream().filter(x -> x.getId() == idCliente).findFirst().orElse(null);
            if (c != null) {
                tablaClientes.getSelectionModel().select(c);
                tablaClientes.scrollTo(c);
                cargar(c);
            } else if (seleccionado != null) {
                nuevo();
            }
        } catch (NegocioException e) {
            AlertaUtil.error("Clientes", e.getMessage());
        }
    }

    @FXML
    private void nuevo() {
        seleccionado = null;
        tablaClientes.getSelectionModel().clearSelection();
        txtDocumento.clear();
        txtNombre.clear();
        txtTelefono.clear();
        lblModo.setText("Nuevo cliente");
        btnGuardar.setText("Registrar cliente");
        btnEliminar.setVisible(false);
        btnEliminar.setManaged(false);
        habilitarEdicion(true);
        lblProteccion.setText("");
        actualizarDocumento();
        txtDocumento.requestFocus();
    }

    @FXML
    private void guardar() {
        try {
            Cliente c = seleccionado == null
                    ? clienteService.registrar(txtDocumento.getText(), txtNombre.getText(), txtTelefono.getText())
                    : clienteService.actualizar(seleccionado.getId(), txtDocumento.getText(), txtNombre.getText(),
                    txtTelefono.getText());
            AlertaUtil.info(seleccionado == null ? "Cliente registrado" : "Cliente actualizado",
                    "«" + c.getNombre() + "» se guardó correctamente.");
            recargar(c.getId());
        } catch (NegocioException e) {
            AlertaUtil.advertencia("No se puede guardar", e.getMessage());
        }
    }

    @FXML
    private void eliminar() {
        Cliente c = seleccionado;
        if (c == null) {
            return;
        }
        if (!AlertaUtil.confirmar("Eliminar cliente", "¿Eliminar a «" + c.getNombre() + "» ("
                + c.getTipoDocumento() + " " + c.getNumDocumento() + ")?\nEsta acción no se puede deshacer.")) {
            return;
        }
        try {
            clienteService.eliminar(c.getId());
            AlertaUtil.info("Cliente eliminado", "«" + c.getNombre() + "» fue eliminado.");
            nuevo();
            recargar(0);
        } catch (NegocioException e) {
            AlertaUtil.error("No se puede eliminar", e.getMessage());
        }
    }

    private void cargar(Cliente c) {
        seleccionado = c;
        txtDocumento.setText(c.getNumDocumento());
        txtNombre.setText(c.getNombre());
        txtTelefono.setText(c.getTelefono() == null ? "" : c.getTelefono());
        lblModo.setText("Editar cliente");
        btnGuardar.setText("Guardar cambios");
        btnEliminar.setVisible(true);
        btnEliminar.setManaged(true);

        boolean editable = ClienteService.esEditable(c.getId());
        habilitarEdicion(editable);
        btnEliminar.setDisable(!editable || c.getCantidadVentas() > 0);
        if (!editable) {
            lblProteccion.setText("Cliente protegido: «Público General» se usa en las ventas sin documento "
                    + "y no se puede modificar ni eliminar.");
        } else if (c.getCantidadVentas() > 0) {
            lblProteccion.setText("Tiene " + c.getCantidadVentas()
                    + (c.getCantidadVentas() == 1 ? " venta registrada" : " ventas registradas")
                    + ": puede editar sus datos, pero no eliminarlo.");
        } else {
            lblProteccion.setText("");
        }
        actualizarDocumento();
    }

    private void habilitarEdicion(boolean editable) {
        txtDocumento.setDisable(!editable);
        txtNombre.setDisable(!editable);
        txtTelefono.setDisable(!editable);
        btnGuardar.setDisable(!editable);
    }

    /** Pista en vivo: tipo de documento detectado (DNI/RUC) y dígitos que faltan. */
    private void actualizarDocumento() {
        String doc = txtDocumento.getText() == null ? "" : txtDocumento.getText();
        String tel = txtTelefono.getText() == null ? "" : txtTelefono.getText();
        boolean protegido = seleccionado != null && !ClienteService.esEditable(seleccionado.getId());
        lblTipo.setText(protegido || !Validacion.esDocumentoCliente(doc) ? "" : (doc.length() == 8 ? "DNI" : "RUC"));

        String mensaje;
        boolean error = false;
        if (protegido) {
            mensaje = "";
        } else if (doc.isEmpty()) {
            mensaje = "Persona: DNI de 8 dígitos. Empresa: RUC de 11 dígitos.";
        } else if (doc.length() < 8) {
            mensaje = "Faltan " + (8 - doc.length()) + " dígitos para un DNI.";
            error = true;
        } else if (doc.length() > 8 && doc.length() < 11) {
            mensaje = "Faltan " + (11 - doc.length()) + " dígitos para un RUC.";
            error = true;
        } else if (!tel.isEmpty() && tel.length() < 9) {
            mensaje = "El teléfono debe tener 9 dígitos (lleva " + tel.length() + ") o quedar vacío.";
            error = true;
        } else {
            mensaje = doc.length() == 8 ? "DNI válido." : "RUC válido.";
        }
        lblDocumento.setText(mensaje);
        lblDocumento.getStyleClass().setAll("label", error ? "hint-error" : "hint");
        lblDocumento.setManaged(!mensaje.isEmpty());
    }

    private void actualizarConteo() {
        lblConteo.setText(filtrada.size() == clientes.size()
                ? clientes.size() + " en total"
                : filtrada.size() + " de " + clientes.size());
    }
}
