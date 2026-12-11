package com.storepro.controller;

import com.storepro.model.Categoria;
import com.storepro.service.CategoriaService;
import com.storepro.service.NegocioException;
import com.storepro.util.AlertaUtil;
import com.storepro.util.Validacion;
import com.storepro.util.ValidadorUI;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.control.cell.PropertyValueFactory;

import java.text.Collator;
import java.util.Locale;

/**
 * Mantenimiento › Categorías: crear, renombrar y eliminar.
 * La UI avisa en vivo de nombres repetidos (sin distinguir mayúsculas, tildes ni espacios)
 * y bloquea el borrado de categorías con productos; {@link CategoriaService} y MySQL
 * vuelven a aplicar ambas reglas.
 */
public class CategoriasController implements Refrescable {

    @FXML private Label lblConteo;
    @FXML private TableView<Categoria> tablaCategorias;
    @FXML private TableColumn<Categoria, String> colNombre;
    @FXML private TableColumn<Categoria, String> colDescripcion;
    @FXML private TableColumn<Categoria, Integer> colProductos;

    @FXML private Label lblModo;
    @FXML private TextField txtNombre;
    @FXML private Label lblNombreEstado;
    @FXML private TextField txtDescripcion;
    @FXML private Label lblProteccion;
    @FXML private Button btnEliminar;
    @FXML private Button btnGuardar;

    private final CategoriaService categoriaService = new CategoriaService();
    private final ObservableList<Categoria> categorias = FXCollections.observableArrayList();
    /** Compara como MySQL (utf8mb4_unicode_ci): sin mayúsculas ni tildes. */
    private final Collator comparador = Collator.getInstance(Locale.forLanguageTag("es-PE"));
    private Categoria seleccionada;
    private Runnable alCambiar = () -> { };

    @FXML
    public void initialize() {
        comparador.setStrength(Collator.PRIMARY);
        colNombre.setCellValueFactory(new PropertyValueFactory<>("nombre"));
        colDescripcion.setCellValueFactory(new PropertyValueFactory<>("descripcion"));
        colProductos.setCellValueFactory(new PropertyValueFactory<>("cantidadProductos"));
        tablaCategorias.setItems(categorias);
        tablaCategorias.getSelectionModel().selectedItemProperty().addListener((o, a, c) -> {
            if (c != null) {
                cargar(c);
            }
        });

        txtNombre.setTextFormatter(ValidadorUI.longitudMaxima(CategoriaService.MAX_NOMBRE));
        txtDescripcion.setTextFormatter(ValidadorUI.longitudMaxima(CategoriaService.MAX_DESCRIPCION));
        txtNombre.textProperty().addListener((o, a, b) -> validarNombre());
        txtNombre.setOnAction(e -> guardar());
        txtDescripcion.setOnAction(e -> guardar());
        nueva();
    }

    /** Se ejecuta tras crear, renombrar o eliminar una categoría. */
    void setAlCambiar(Runnable accion) {
        alCambiar = accion == null ? () -> { } : accion;
    }

    @Override
    public void refrescar() {
        recargar(seleccionada == null ? 0 : seleccionada.getIdCategoria());
    }

    private void recargar(int idCategoria) {
        try {
            categorias.setAll(categoriaService.listar());
            lblConteo.setText(categorias.size() + " en total");
            Categoria c = categorias.stream().filter(x -> x.getIdCategoria() == idCategoria).findFirst().orElse(null);
            if (c != null) {
                tablaCategorias.getSelectionModel().select(c);
                cargar(c);
            } else if (seleccionada != null) {
                nueva();
            } else {
                validarNombre();
            }
        } catch (NegocioException e) {
            AlertaUtil.error("Categorías", e.getMessage());
        }
    }

    @FXML
    private void nueva() {
        seleccionada = null;
        tablaCategorias.getSelectionModel().clearSelection();
        txtNombre.clear();
        txtDescripcion.clear();
        lblModo.setText("Nueva categoría");
        btnGuardar.setText("Crear categoría");
        btnEliminar.setVisible(false);
        btnEliminar.setManaged(false);
        lblProteccion.setText("");
        validarNombre();
        txtNombre.requestFocus();
    }

    @FXML
    private void guardar() {
        if (btnGuardar.isDisabled()) {
            return;
        }
        try {
            Categoria c = seleccionada == null
                    ? categoriaService.registrar(txtNombre.getText(), txtDescripcion.getText())
                    : categoriaService.actualizar(seleccionada.getIdCategoria(), txtNombre.getText(),
                    txtDescripcion.getText());
            AlertaUtil.info(seleccionada == null ? "Categoría creada" : "Categoría actualizada",
                    "La categoría «" + c.getNombre() + "» se guardó correctamente.");
            recargar(c.getIdCategoria());
            alCambiar.run();
        } catch (NegocioException e) {
            AlertaUtil.advertencia("No se puede guardar", e.getMessage());
        }
    }

    @FXML
    private void eliminar() {
        Categoria c = seleccionada;
        if (c == null) {
            return;
        }
        if (!AlertaUtil.confirmar("Eliminar categoría", "¿Eliminar la categoría «" + c.getNombre()
                + "»?\nEsta acción no se puede deshacer.")) {
            return;
        }
        try {
            categoriaService.eliminar(c.getIdCategoria());
            AlertaUtil.info("Categoría eliminada", "La categoría «" + c.getNombre() + "» fue eliminada.");
            nueva();
            recargar(0);
            alCambiar.run();
        } catch (NegocioException e) {
            AlertaUtil.error("No se puede eliminar", e.getMessage());
        }
    }

    private void cargar(Categoria c) {
        seleccionada = c;
        txtNombre.setText(c.getNombre());
        txtDescripcion.setText(c.getDescripcion() == null ? "" : c.getDescripcion());
        lblModo.setText("Editar categoría");
        btnGuardar.setText("Guardar cambios");
        btnEliminar.setVisible(true);
        btnEliminar.setManaged(true);
        int n = c.getCantidadProductos();
        btnEliminar.setDisable(n > 0);
        lblProteccion.setText(n == 0 ? "" : "Tiene " + n + (n == 1 ? " producto asociado" : " productos asociados")
                + ": para eliminarla, primero asígnelos a otra categoría en Productos.");
        validarNombre();
    }

    /** Aviso en vivo de nombre vacío o repetido; deshabilita Guardar mientras no sea válido. */
    private void validarNombre() {
        String nombre = Validacion.normalizarEspacios(txtNombre.getText());
        int idActual = seleccionada == null ? 0 : seleccionada.getIdCategoria();
        Categoria repetida = categorias.stream()
                .filter(c -> c.getIdCategoria() != idActual && comparador.compare(c.getNombre(), nombre) == 0)
                .findFirst().orElse(null);
        if (nombre.isEmpty()) {
            lblNombreEstado.setText("Obligatorio. Máximo " + CategoriaService.MAX_NOMBRE + " caracteres.");
            lblNombreEstado.getStyleClass().setAll("label", "hint");
        } else if (repetida != null) {
            lblNombreEstado.setText("Ya existe la categoría «" + repetida.getNombre() + "».");
            lblNombreEstado.getStyleClass().setAll("label", "hint-error");
        } else {
            lblNombreEstado.setText("");
        }
        lblNombreEstado.setManaged(!lblNombreEstado.getText().isEmpty());
        btnGuardar.setDisable(nombre.isEmpty() || repetida != null);
    }
}
