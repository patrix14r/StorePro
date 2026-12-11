-- =====================================================================
--  StorePro POS — Script maestro de base de datos (MySQL 8.0.16+)
--  ---------------------------------------------------------------------
--  Reproducible: crea la BD si no existe y RECREA todas las tablas,
--  procedimientos, vistas y datos de prueba.
--  ⚠  Ejecutarlo borra los datos existentes de storepro_db.
--
--  Uso:  mysql -u root -p < database/storepro.sql
--        (o ábrelo en MySQL Workbench y ejecuta todo con ⚡)
-- =====================================================================

CREATE DATABASE IF NOT EXISTS storepro_db
    CHARACTER SET utf8mb4
    COLLATE utf8mb4_unicode_ci;

USE storepro_db;

SET NAMES utf8mb4;

-- ---------------------------------------------------------------------
--  Limpieza (orden inverso de dependencias)
-- ---------------------------------------------------------------------
DROP VIEW IF EXISTS vw_proveedores_por_producto;
DROP PROCEDURE IF EXISTS sp_actualizar_producto;
DROP PROCEDURE IF EXISTS sp_agregar_stock;
DROP PROCEDURE IF EXISTS sp_demo_historial;

DROP TABLE IF EXISTS detalle_compras;
DROP TABLE IF EXISTS compras;
DROP TABLE IF EXISTS detalle_ventas;
DROP TABLE IF EXISTS ventas;
DROP TABLE IF EXISTS proveedor_producto;
DROP TABLE IF EXISTS productos;
DROP TABLE IF EXISTS categorias;
DROP TABLE IF EXISTS clientes;
DROP TABLE IF EXISTS proveedores;
DROP TABLE IF EXISTS usuarios;

-- =====================================================================
--  TABLAS
-- =====================================================================

-- 1. Categorías
CREATE TABLE categorias (
    id_categoria INT          NOT NULL AUTO_INCREMENT,
    nombre       VARCHAR(50)  NOT NULL,
    descripcion  VARCHAR(100) NULL,
    CONSTRAINT pk_categorias PRIMARY KEY (id_categoria),
    -- La colación utf8mb4_unicode_ci compara sin distinguir mayúsculas ni tildes:
    -- 'bebidas' y 'Bebidas' son duplicados. El servicio además normaliza los espacios.
    CONSTRAINT uq_categorias_nombre UNIQUE (nombre),
    CONSTRAINT ck_categorias_nombre CHECK (CHAR_LENGTH(TRIM(nombre)) > 0)
) ENGINE = InnoDB;

-- 2. Productos
CREATE TABLE productos (
    id_producto   INT           NOT NULL AUTO_INCREMENT,
    codigo_barras VARCHAR(20)   NOT NULL,
    nombre        VARCHAR(100)  NOT NULL,
    precio_compra DECIMAL(10,2) NOT NULL,
    precio_venta  DECIMAL(10,2) NOT NULL,
    stock         INT           NOT NULL DEFAULT 0,
    id_categoria  INT           NULL,
    CONSTRAINT pk_productos PRIMARY KEY (id_producto),
    CONSTRAINT uq_productos_codigo UNIQUE (codigo_barras),
    -- RESTRICT: una categoría con productos asociados no puede eliminarse.
    CONSTRAINT fk_productos_categoria FOREIGN KEY (id_categoria)
        REFERENCES categorias (id_categoria) ON UPDATE CASCADE ON DELETE RESTRICT,
    CONSTRAINT ck_productos_codigo        CHECK (codigo_barras REGEXP '^[0-9A-Za-z-]{3,20}$'),
    CONSTRAINT ck_productos_nombre        CHECK (CHAR_LENGTH(TRIM(nombre)) > 0),
    CONSTRAINT ck_productos_precio_compra CHECK (precio_compra > 0),
    CONSTRAINT ck_productos_precio_venta  CHECK (precio_venta > 0),
    CONSTRAINT ck_productos_stock         CHECK (stock >= 0)
) ENGINE = InnoDB;

-- 3. Usuarios (contraseñas con hash PBKDF2-HMAC-SHA256, nunca texto plano)
CREATE TABLE usuarios (
    id_usuario      INT          NOT NULL AUTO_INCREMENT,
    username        VARCHAR(20)  NOT NULL,
    password        VARCHAR(255) NOT NULL,
    nombre_completo VARCHAR(100) NOT NULL,
    rol             VARCHAR(20)  NOT NULL,
    CONSTRAINT pk_usuarios PRIMARY KEY (id_usuario),
    CONSTRAINT uq_usuarios_username UNIQUE (username),
    CONSTRAINT ck_usuarios_rol CHECK (rol IN ('Administrador', 'Cajero'))
) ENGINE = InnoDB;

-- 4. Clientes (id_cliente = 1 es "Público General", protegido por triggers)
--    documento: DNI de 8 dígitos (persona) o RUC de 11 dígitos (empresa).
CREATE TABLE clientes (
    id_cliente      INT          NOT NULL AUTO_INCREMENT,
    documento       VARCHAR(11)  NOT NULL,
    nombre_completo VARCHAR(100) NOT NULL,
    telefono        VARCHAR(9)   NULL,
    CONSTRAINT pk_clientes PRIMARY KEY (id_cliente),
    CONSTRAINT uq_clientes_documento UNIQUE (documento),
    CONSTRAINT ck_clientes_documento CHECK (documento REGEXP '^([0-9]{8}|[0-9]{11})$'),
    CONSTRAINT ck_clientes_nombre    CHECK (CHAR_LENGTH(TRIM(nombre_completo)) > 0),
    CONSTRAINT ck_clientes_telefono CHECK (telefono IS NULL OR telefono REGEXP '^[0-9]{9}$')
) ENGINE = InnoDB;

-- 5. Proveedores
CREATE TABLE proveedores (
    id_proveedor INT          NOT NULL AUTO_INCREMENT,
    ruc          VARCHAR(11)  NOT NULL,
    razon_social VARCHAR(100) NOT NULL,
    telefono     VARCHAR(9)   NULL,
    CONSTRAINT pk_proveedores PRIMARY KEY (id_proveedor),
    CONSTRAINT uq_proveedores_ruc UNIQUE (ruc),
    CONSTRAINT ck_proveedores_ruc      CHECK (ruc REGEXP '^[0-9]{11}$'),
    CONSTRAINT ck_proveedores_razon    CHECK (CHAR_LENGTH(TRIM(razon_social)) > 0),
    CONSTRAINT ck_proveedores_telefono CHECK (telefono IS NULL OR telefono REGEXP '^[0-9]{9}$')
) ENGINE = InnoDB;

-- 6. Proveedor ↔ Producto (N:M) con precio referencial de compra
CREATE TABLE proveedor_producto (
    id_proveedor       INT           NOT NULL,
    id_producto        INT           NOT NULL,
    precio_referencial DECIMAL(10,2) NOT NULL,
    actualizado_en     DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT pk_proveedor_producto PRIMARY KEY (id_proveedor, id_producto),
    CONSTRAINT fk_pp_proveedor FOREIGN KEY (id_proveedor)
        REFERENCES proveedores (id_proveedor) ON UPDATE CASCADE ON DELETE CASCADE,
    CONSTRAINT fk_pp_producto FOREIGN KEY (id_producto)
        REFERENCES productos (id_producto) ON UPDATE CASCADE ON DELETE CASCADE,
    CONSTRAINT ck_pp_precio CHECK (precio_referencial > 0)
) ENGINE = InnoDB;

CREATE INDEX ix_pp_producto ON proveedor_producto (id_producto);

-- 7. Ventas (cabecera)
--    Una venta nunca se borra: al anularla pasa a estado 'Anulada' (con fecha y usuario
--    que la anuló) y su stock se devuelve en la misma transacción (VentaDAO.anularVenta).
CREATE TABLE ventas (
    id_venta         INT           NOT NULL AUTO_INCREMENT,
    id_cliente       INT           NOT NULL DEFAULT 1,
    id_usuario       INT           NOT NULL,
    fecha            DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    total            DECIMAL(10,2) NOT NULL,
    estado           VARCHAR(10)   NOT NULL DEFAULT 'Activa',
    anulada_en       DATETIME      NULL,
    id_usuario_anula INT           NULL,
    CONSTRAINT pk_ventas PRIMARY KEY (id_venta),
    CONSTRAINT fk_ventas_cliente FOREIGN KEY (id_cliente) REFERENCES clientes (id_cliente),
    CONSTRAINT fk_ventas_usuario FOREIGN KEY (id_usuario) REFERENCES usuarios (id_usuario),
    CONSTRAINT fk_ventas_usuario_anula FOREIGN KEY (id_usuario_anula) REFERENCES usuarios (id_usuario),
    CONSTRAINT ck_ventas_total CHECK (total > 0),
    CONSTRAINT ck_ventas_estado CHECK (estado IN ('Activa', 'Anulada')),
    -- Una venta activa no tiene datos de anulación; una anulada siempre los tiene.
    CONSTRAINT ck_ventas_anulacion CHECK (
        (estado = 'Activa'  AND anulada_en IS NULL     AND id_usuario_anula IS NULL) OR
        (estado = 'Anulada' AND anulada_en IS NOT NULL AND id_usuario_anula IS NOT NULL))
) ENGINE = InnoDB;

-- Los reportes filtran por rango de fechas (y casi siempre por estado).
CREATE INDEX ix_ventas_fecha ON ventas (fecha, estado);

-- 8. Detalle de ventas
--    costo_unitario guarda el precio de compra del producto en el momento de la venta:
--    la ganancia estimada de un periodo no cambia si luego se edita el costo del producto.
CREATE TABLE detalle_ventas (
    id_detalle_venta INT           NOT NULL AUTO_INCREMENT,
    id_venta         INT           NOT NULL,
    id_producto      INT           NOT NULL,
    cantidad         INT           NOT NULL,
    precio_unitario  DECIMAL(10,2) NOT NULL,
    subtotal         DECIMAL(10,2) NOT NULL,
    costo_unitario   DECIMAL(10,2) NOT NULL,
    CONSTRAINT pk_detalle_ventas PRIMARY KEY (id_detalle_venta),
    CONSTRAINT fk_dv_venta    FOREIGN KEY (id_venta)    REFERENCES ventas (id_venta),
    CONSTRAINT fk_dv_producto FOREIGN KEY (id_producto) REFERENCES productos (id_producto),
    CONSTRAINT ck_dv_cantidad CHECK (cantidad > 0),
    CONSTRAINT ck_dv_precio   CHECK (precio_unitario > 0),
    CONSTRAINT ck_dv_subtotal CHECK (subtotal > 0),
    CONSTRAINT ck_dv_costo    CHECK (costo_unitario > 0)
) ENGINE = InnoDB;

-- 9. Compras a proveedores (cabecera)
CREATE TABLE compras (
    id_compra    INT           NOT NULL AUTO_INCREMENT,
    id_proveedor INT           NOT NULL,
    id_usuario   INT           NOT NULL,
    fecha        DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    total        DECIMAL(10,2) NOT NULL,
    CONSTRAINT pk_compras PRIMARY KEY (id_compra),
    CONSTRAINT fk_compras_proveedor FOREIGN KEY (id_proveedor) REFERENCES proveedores (id_proveedor),
    CONSTRAINT fk_compras_usuario   FOREIGN KEY (id_usuario)   REFERENCES usuarios (id_usuario),
    CONSTRAINT ck_compras_total CHECK (total > 0)
) ENGINE = InnoDB;

CREATE INDEX ix_compras_fecha ON compras (fecha);

-- 10. Detalle de compras
CREATE TABLE detalle_compras (
    id_detalle_compra INT           NOT NULL AUTO_INCREMENT,
    id_compra         INT           NOT NULL,
    id_producto       INT           NOT NULL,
    cantidad          INT           NOT NULL,
    precio_compra     DECIMAL(10,2) NOT NULL,
    subtotal          DECIMAL(10,2) NOT NULL,
    CONSTRAINT pk_detalle_compras PRIMARY KEY (id_detalle_compra),
    CONSTRAINT fk_dc_compra   FOREIGN KEY (id_compra)   REFERENCES compras (id_compra),
    CONSTRAINT fk_dc_producto FOREIGN KEY (id_producto) REFERENCES productos (id_producto),
    CONSTRAINT ck_dc_cantidad CHECK (cantidad > 0),
    CONSTRAINT ck_dc_precio   CHECK (precio_compra > 0),
    CONSTRAINT ck_dc_subtotal CHECK (subtotal > 0)
) ENGINE = InnoDB;

-- =====================================================================
--  PROCEDIMIENTOS ALMACENADOS Y TRIGGERS
-- =====================================================================
DELIMITER //

-- El cliente "Público General" (id 1) no puede modificarse ni eliminarse.
CREATE TRIGGER trg_clientes_proteger_actualizacion
BEFORE UPDATE ON clientes
FOR EACH ROW
BEGIN
    IF OLD.id_cliente = 1 THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'El cliente Público General está protegido y no puede modificarse.';
    END IF;
END //

CREATE TRIGGER trg_clientes_proteger_eliminacion
BEFORE DELETE ON clientes
FOR EACH ROW
BEGIN
    IF OLD.id_cliente = 1 THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'El cliente Público General está protegido y no puede eliminarse.';
    END IF;
END //

-- El Administrador principal (id 1) no se elimina ni deja de ser Administrador.
-- Defensa en profundidad: UsuarioService y la UI ya lo impiden; esto cubre cualquier
-- otro acceso directo a la base de datos.
CREATE TRIGGER trg_usuarios_proteger_principal_actualizacion
BEFORE UPDATE ON usuarios
FOR EACH ROW
BEGIN
    IF OLD.id_usuario = 1 AND (NEW.id_usuario <> 1 OR NEW.rol <> 'Administrador') THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'El Administrador principal está protegido y no puede cambiar de rol.';
    END IF;
END //

CREATE TRIGGER trg_usuarios_proteger_principal_eliminacion
BEFORE DELETE ON usuarios
FOR EACH ROW
BEGIN
    IF OLD.id_usuario = 1 THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'El Administrador principal está protegido y no puede eliminarse.';
    END IF;
END //

-- Las ventas no se eliminan (se anulan) y una venta anulada ya no cambia:
-- así el historial y los cierres de caja no pueden alterarse después.
CREATE TRIGGER trg_ventas_proteger_eliminacion
BEFORE DELETE ON ventas
FOR EACH ROW
BEGIN
    SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Las ventas no se eliminan: anúlela desde el historial.';
END //

CREATE TRIGGER trg_ventas_proteger_anulada
BEFORE UPDATE ON ventas
FOR EACH ROW
BEGIN
    IF OLD.estado = 'Anulada' THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'La venta ya fue anulada y no puede modificarse.';
    END IF;
END //

-- Actualiza nombre, precio de venta y stock de un producto (Mantenimiento).
CREATE PROCEDURE sp_actualizar_producto(
    IN p_id     INT,
    IN p_nombre VARCHAR(100),
    IN p_precio DECIMAL(10,2),
    IN p_stock  INT
)
BEGIN
    IF p_nombre IS NULL OR TRIM(p_nombre) = '' THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'El nombre del producto es obligatorio.';
    END IF;
    IF p_precio IS NULL OR p_precio <= 0 THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'El precio de venta debe ser mayor que 0.';
    END IF;
    IF p_stock IS NULL OR p_stock < 0 THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'El stock no puede ser negativo.';
    END IF;
    IF NOT EXISTS (SELECT 1 FROM productos WHERE id_producto = p_id) THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'El producto no existe.';
    END IF;

    UPDATE productos
       SET nombre = TRIM(p_nombre), precio_venta = p_precio, stock = p_stock
     WHERE id_producto = p_id;
END //

-- Suma stock al registrar una compra a proveedor (se ejecuta dentro de la transacción de CompraDAO).
CREATE PROCEDURE sp_agregar_stock(
    IN p_id       INT,
    IN p_cantidad INT
)
BEGIN
    IF p_cantidad IS NULL OR p_cantidad <= 0 THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'La cantidad a ingresar debe ser mayor que 0.';
    END IF;

    UPDATE productos SET stock = stock + p_cantidad WHERE id_producto = p_id;

    IF ROW_COUNT() = 0 THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'El producto no existe.';
    END IF;
END //

DELIMITER ;

-- =====================================================================
--  VISTAS
-- =====================================================================
CREATE VIEW vw_proveedores_por_producto AS
SELECT p.id_producto,
       p.nombre       AS producto,
       pv.id_proveedor,
       pv.razon_social AS proveedor,
       pp.precio_referencial,
       pp.actualizado_en
  FROM proveedor_producto pp
  JOIN productos   p  ON p.id_producto   = pp.id_producto
  JOIN proveedores pv ON pv.id_proveedor = pp.id_proveedor;

-- =====================================================================
--  DATOS DE PRUEBA
-- =====================================================================

-- Usuarios (id 1 = Administrador principal protegido)
--   admin / admin123  → Administrador
--   frank / venta123  → Cajero
INSERT INTO usuarios (id_usuario, username, password, nombre_completo, rol) VALUES
(1, 'admin', 'pbkdf2_sha256$120000$Uu0mteGLMGWVRoefMp3qWg==$7I8sXc4dHSaFxGFEgbvsUW75zX5qJyT5H2ptu1Frnxc=', 'Jair Nolasco',    'Administrador'),
(2, 'frank', 'pbkdf2_sha256$120000$FlU6gD3BgnnOZB1UmTz8pw==$41nCWtYqox6EEObfgVtnba/h3badVCyvGRvNAuPpXN4=', 'Frank Chambergo', 'Cajero');

-- Clientes (id 1 = Público General, usado cuando no se ingresa DNI)
INSERT INTO clientes (id_cliente, documento, nombre_completo, telefono) VALUES
(1, '00000000', 'Público General', NULL),
(2, '45879632', 'María Fernanda Quispe Rojas', '987654321'),
(3, '70123456', 'Luis Alberto Ramírez Soto',  '912345678'),
(4, '41236598', 'Rosa Elena Huamán Torres',   NULL),
(5, '20545678901', 'Restaurante El Buen Sabor S.A.C.', '945112233');

-- Categorías
INSERT INTO categorias (id_categoria, nombre, descripcion) VALUES
(1, 'Bebidas',   'Gaseosas, aguas y jugos'),
(2, 'Lácteos',   'Leche, yogurt y quesos'),
(3, 'Abarrotes', 'Productos de despensa y uso diario'),
(4, 'Snacks',    'Piqueos, galletas y papas'),
(5, 'Limpieza',  'Artículos de aseo y limpieza'),
(6, 'Panadería', NULL);

-- Productos (IDs desde 100)
INSERT INTO productos (id_producto, codigo_barras, nombre, precio_compra, precio_venta, stock, id_categoria) VALUES
(100, '7750123456011', 'Gaseosa Inca Kola 3L',                                8.50, 11.50,  45, 1),
(101, '7750123456022', 'Gaseosa Coca Cola 1.5L',                              5.00,  6.80,  60, 1),
(102, '7750123456033', 'Agua San Luis Sin Gas 1L',                            1.50,  2.50,   6, 1),
(103, '7750123456044', 'Leche Gloria Azul Lata 395g',                         3.00,  4.20, 150, 2),
(104, '7750123456055', 'Yogurt Gloria Fresa 1kg',                             4.50,  6.50,  30, 2),
(105, '7750123456066', 'Mantequilla La Danesa 200g',                          3.80,  5.20,   8, 2),
(106, '7750123456077', 'Arroz Costeño Extra 1kg',                             3.50,  4.90, 100, 3),
(107, '7750123456088', 'Azúcar Rubia Cartavio 1kg',                           2.50,  3.80,  85, 3),
(108, '7750123456099', 'Mayonesa Alacena 475g',                               5.50,  7.50,  70, 3),
(109, '7750123456101', 'Ketchup Alacena 380g',                                5.00,  7.00,  70, 3),
(110, '7750123456102', 'Papas Inka Chips con Sal de Mar bolsa',               4.50,  6.50,  40, 4),
(111, '7750123456103', 'Aceite de Oliva Olivos del Sur botella 200mL',       15.00, 20.60,  32, 3),
(112, '7750123456104', 'Papel higiénico Suave 10 paquetes',                  10.00, 15.00, 100, 5),
(113, '7750123456105', 'Fideos Don Vittorio linguini bolsa 500g',             2.50,  3.80,  55, 3),
(114, '7750123456106', 'Filete de Atún Campomar en Aceite Vegetal lata 150g', 4.00,  5.90,  72, 3),
(115, '7750123456107', 'Papas Pringles original lata 104g',                   6.50,  9.50,  40, 4),
(116, '7750123456108', 'Panetón D''onofrio caja 880g',                       25.00, 32.90,   4, 3),
(117, '7750123456109', 'Piqueo Snax bolsa 55g',                               1.50,  2.50,  53, 4),
(118, '7750123456110', 'Snack Cuates tradicionales bolsa 100g',               0.60,  1.00,  90, 4),
(119, '7750123456111', 'Galletas de soda San Jorge paquete 7 unidades',       3.00,  4.50,  39, 4),
(120, '7750123456112', 'Galleta Oreo sabor original empaque 135g',            2.00,  3.50,  74, 4),
(121, '7750123456113', 'Galleta Morochas clásicas 30g',                       1.20,  2.20,   9, 4),
(122, '7750123456114', 'Galleta Casino unidad 43g',                           1.80,  3.00,  81, 4);

-- Proveedores (datos ficticios)
INSERT INTO proveedores (id_proveedor, ruc, razon_social, telefono) VALUES
(1, '20512345671', 'Distribuidora Andina S.A.C.',        '014567890'),
(2, '20601234562', 'Alimentos del Pacífico S.A.',        '987001122'),
(3, '20498765433', 'Comercial Lima Norte E.I.R.L.',      '956778899'),
(4, '20387654324', 'Bebidas y Snacks del Sur S.A.C.',    NULL);

-- Relación proveedor ↔ producto con precio referencial
INSERT INTO proveedor_producto (id_proveedor, id_producto, precio_referencial) VALUES
-- Distribuidora Andina: bebidas y lácteos
(1, 100, 8.40), (1, 101, 4.95), (1, 102, 1.45), (1, 103, 2.95), (1, 104, 4.40), (1, 105, 3.75),
-- Alimentos del Pacífico: abarrotes
(2, 106, 3.45), (2, 107, 2.45), (2, 108, 5.40), (2, 109, 4.90), (2, 111, 14.80),
(2, 113, 2.40), (2, 114, 3.90), (2, 116, 24.50), (2, 103, 3.05),
-- Comercial Lima Norte: limpieza y abarrotes varios
(3, 112, 9.80), (3, 106, 3.55), (3, 107, 2.55), (3, 116, 25.20),
-- Bebidas y Snacks del Sur: snacks y bebidas
(4, 110, 4.40), (4, 115, 6.30), (4, 117, 1.45), (4, 118, 0.58), (4, 119, 2.90),
(4, 120, 1.95), (4, 121, 1.15), (4, 122, 1.75), (4, 100, 8.60), (4, 101, 5.10);

-- ---------------------------------------------------------------------
--  Historial de demostración: ~6 meses de ventas y compras con fechas
--  relativas a hoy, para que el Panel (7 días / este mes / 6 meses), el
--  Historial de ventas y el Cierre de caja muestren datos reales.
--  Es determinista (sin RAND): ejecutar el script dos veces da lo mismo.
--  El stock sembrado arriba es el stock ACTUAL; este historial no lo modifica.
-- ---------------------------------------------------------------------
DELIMITER //

CREATE PROCEDURE sp_demo_historial()
BEGIN
    DECLARE v_dia      INT DEFAULT 182;
    DECLARE v_tickets  INT;
    DECLARE v_t        INT;
    DECLARE v_lineas   INT;
    DECLARE v_l        INT;
    DECLARE v_semilla  INT;
    DECLARE v_venta    INT;
    DECLARE v_compra   INT;
    DECLARE v_producto INT;
    DECLARE v_cantidad INT;
    DECLARE v_precio   DECIMAL(10,2);
    DECLARE v_fecha    DATETIME;
    DECLARE v_prov     INT;
    DECLARE v_items    INT;

    WHILE v_dia >= 1 DO
        -- Más movimiento los fines de semana y una ligera tendencia creciente.
        SET v_tickets = 3 + MOD(v_dia * 7, 4) + FLOOR((182 - v_dia) / 60)
                      + IF(DAYOFWEEK(CURDATE() - INTERVAL v_dia DAY) IN (1, 7), 2, 0);
        SET v_t = 1;
        WHILE v_t <= v_tickets DO
            SET v_semilla = v_dia * 31 + v_t * 17;
            SET v_fecha = CURDATE() - INTERVAL v_dia DAY
                        + INTERVAL (8 + MOD(v_semilla, 13)) HOUR
                        + INTERVAL MOD(v_semilla * 7, 60) MINUTE;

            INSERT INTO ventas (id_cliente, id_usuario, fecha, total)
            VALUES (IF(MOD(v_semilla, 5) = 0, 2 + MOD(v_semilla, 4), 1),
                    IF(MOD(v_semilla, 3) = 0, 1, 2), v_fecha, 0.01);
            SET v_venta = LAST_INSERT_ID();

            SET v_lineas = 1 + MOD(v_semilla, 4);
            SET v_l = 1;
            WHILE v_l <= v_lineas DO
                SET v_producto = 100 + MOD(v_semilla + v_l * 5, 23);
                SET v_cantidad = 1 + MOD(v_semilla + v_l, 3);
                INSERT INTO detalle_ventas (id_venta, id_producto, cantidad, precio_unitario, subtotal, costo_unitario)
                SELECT v_venta, id_producto, v_cantidad, precio_venta, precio_venta * v_cantidad, precio_compra
                  FROM productos WHERE id_producto = v_producto;
                SET v_l = v_l + 1;
            END WHILE;

            UPDATE ventas
               SET total = (SELECT SUM(subtotal) FROM detalle_ventas WHERE id_venta = v_venta)
             WHERE id_venta = v_venta;

            -- Algunas ventas se anularon minutos después (el stock ya se devolvió).
            IF MOD(v_semilla, 29) = 0 THEN
                UPDATE ventas
                   SET estado = 'Anulada', anulada_en = v_fecha + INTERVAL 12 MINUTE, id_usuario_anula = 1
                 WHERE id_venta = v_venta;
            END IF;
            SET v_t = v_t + 1;
        END WHILE;

        -- Una compra a proveedor cada 6 días, rotando proveedores.
        IF MOD(v_dia, 6) = 0 THEN
            SET v_prov = 1 + MOD(v_dia / 6, 4);
            INSERT INTO compras (id_proveedor, id_usuario, fecha, total)
            VALUES (v_prov, 1, CURDATE() - INTERVAL v_dia DAY + INTERVAL 9 HOUR, 0.01);
            SET v_compra = LAST_INSERT_ID();
            SET v_items = 3 + MOD(v_dia, 3);
            SET v_l = 0;
            WHILE v_l < v_items DO
                SET v_producto = NULL;
                SELECT id_producto, precio_referencial INTO v_producto, v_precio
                  FROM proveedor_producto WHERE id_proveedor = v_prov
                 ORDER BY id_producto LIMIT 1 OFFSET v_l;
                IF v_producto IS NOT NULL THEN
                    SET v_cantidad = 12 * (1 + MOD(v_dia + v_l, 3));
                    INSERT INTO detalle_compras (id_compra, id_producto, cantidad, precio_compra, subtotal)
                    VALUES (v_compra, v_producto, v_cantidad, v_precio, v_precio * v_cantidad);
                END IF;
                SET v_l = v_l + 1;
            END WHILE;
            UPDATE compras
               SET total = (SELECT SUM(subtotal) FROM detalle_compras WHERE id_compra = v_compra)
             WHERE id_compra = v_compra;
        END IF;

        SET v_dia = v_dia - 1;
    END WHILE;
END //

DELIMITER ;

CALL sp_demo_historial();
DROP PROCEDURE sp_demo_historial;

-- Ventas de hoy (para la tarjeta "Ventas de hoy" del Panel).
INSERT INTO ventas (id_cliente, id_usuario, fecha, total) VALUES (2, 2, NOW() - INTERVAL 2 HOUR, 21.60);
SET @venta = LAST_INSERT_ID();
INSERT INTO detalle_ventas (id_venta, id_producto, cantidad, precio_unitario, subtotal, costo_unitario) VALUES
(@venta, 106, 2, 4.90, 9.80, 3.50), (@venta, 107, 1, 3.80, 3.80, 2.50),
(@venta, 109, 1, 7.00, 7.00, 5.00), (@venta, 118, 1, 1.00, 1.00, 0.60);

INSERT INTO ventas (id_cliente, id_usuario, fecha, total) VALUES (1, 1, NOW() - INTERVAL 30 MINUTE, 13.30);
SET @venta = LAST_INSERT_ID();
INSERT INTO detalle_ventas (id_venta, id_producto, cantidad, precio_unitario, subtotal, costo_unitario) VALUES
(@venta, 101, 1, 6.80, 6.80, 5.00), (@venta, 104, 1, 6.50, 6.50, 4.50);
