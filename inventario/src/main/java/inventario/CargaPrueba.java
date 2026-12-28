package inventario;

import inventario.modelo.Producto;
import inventario.repositorio.BaseDatos;
import inventario.repositorio.SqliteProductoRepository;
import inventario.servicio.ProductoService;
import java.nio.file.*;

/** SOLO PARA PRUEBAS. Ejecutar con el programa cerrado. */
public class CargaPrueba {
    public static void main(String[] args) throws Exception {
        Path carpeta = Path.of(System.getProperty("user.home"), "InventarioTienda");
        Files.createDirectories(carpeta);
        BaseDatos bd = new BaseDatos("jdbc:sqlite:" + carpeta.resolve("inventario.db"));
        bd.inicializar();

        cargar(new ProductoService(new SqliteProductoRepository(bd)));
        // limpiar(bd);   // Para limpiar: comenta la línea de arriba y descomenta esta y el método del final
    }

    private static void cargar(ProductoService servicio) {
        // nombre, categoría, costo y precio en centavos, cantidad, mínimo, código
        Object[][] datos = {
            {"Agua 600ml", "Bebidas", 50, 100, 48, 12, "101"},
            {"Refresco cola 2L", "Bebidas", 150, 250, 24, 6, "102"},
            {"Jugo de naranja 1L", "Bebidas", 120, 200, 15, 5, "103"},
            {"Malta 355ml", "Bebidas", 70, 125, 4, 10, "104"},
            {"Arroz 1kg", "Abarrotes", 90, 140, 60, 15, "201"},
            {"Harina de maíz 1kg", "Abarrotes", 95, 150, 50, 15, "202"},
            {"Pasta 500g", "Abarrotes", 80, 135, 40, 10, "203"},
            {"Azúcar 1kg", "Abarrotes", 110, 170, 8, 10, "204"},
            {"Café molido 200g", "Abarrotes", 250, 390, 20, 5, "205"},
            {"Aceite 1L", "Abarrotes", 280, 400, 0, 6, "206"},
            {"Sal 1kg", "Abarrotes", 40, 75, 30, 5, ""},
            {"Leche en polvo 400g", "Lácteos", 450, 620, 12, 4, "301"},
            {"Queso blanco 500g", "Lácteos", 300, 450, 6, 3, "302"},
            {"Mantequilla 250g", "Lácteos", 180, 275, 10, 4, ""},
            {"Galletas de chocolate", "Golosinas", 45, 90, 80, 20, "401"},
            {"Chocolate en barra", "Golosinas", 60, 110, 35, 10, "402"},
            {"Caramelos surtidos", "Golosinas", 5, 10, 500, 100, ""},
            {"Jabón de baño", "Aseo", 75, 130, 25, 8, "501"},
            {"Detergente 1kg", "Aseo", 220, 340, 14, 5, "502"},
            {"Papel higiénico x4", "Aseo", 160, 250, 3, 8, "503"},
            {"Cuaderno 100 hojas", "Papelería", 90, 175, 22, 5, "601"},
            {"Bolígrafo azul", "Papelería", 15, 40, 100, 20, "602"},
        };
        int nuevos = 0;
        for (Object[] d : datos) {
            try {
                servicio.guardar(new Producto(0, (String) d[0], (String) d[1], (int) d[2], (int) d[3],
                        (int) d[4], (int) d[5], (String) d[6]));
                nuevos++;
            } catch (IllegalArgumentException e) {
                System.out.println("Omitido " + d[0] + ": " + e.getMessage());
            }
        }
        System.out.println("Productos cargados: " + nuevos);
    }

    // ===== LIMPIEZA: borra TODOS los productos, ventas, movimientos y cortes (conserva tu cuenta) =====
    // private static void limpiar(BaseDatos bd) throws java.sql.SQLException {
    //     try (var c = bd.conectar(); var s = c.createStatement()) {
    //         c.setAutoCommit(false);
    //         for (String tabla : new String[]{"detalle_devoluciones", "devoluciones", "abonos",
    //                 "ajustes_cuenta", "movimientos", "detalle_ventas", "ventas", "clientes",
    //                 "cortes_caja", "productos", "categorias"})
    //             s.executeUpdate("DELETE FROM " + tabla);
    //         c.commit();
    //         System.out.println("Base limpia");
    //     }
    // }
}
