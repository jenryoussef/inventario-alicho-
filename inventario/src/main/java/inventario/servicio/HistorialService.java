package inventario.servicio;

import inventario.modelo.DetalleVenta;
import inventario.modelo.VentaResumen;
import inventario.repositorio.HistorialRepository;
import java.time.LocalDate;
import java.util.*;

public class HistorialService {
    private final HistorialRepository repo;

    public HistorialService(HistorialRepository repo) { this.repo = repo; }

    public List<VentaResumen> ventas(LocalDate desde, LocalDate hasta) { return repo.ventas(desde, hasta); }

    public List<DetalleVenta> detalle(long folio) { return repo.detalle(folio); }

    public long abonosPeriodo(LocalDate desde, LocalDate hasta) { return repo.abonosPeriodo(desde, hasta); }

    public long incobrablesPeriodo(LocalDate desde, LocalDate hasta) { return repo.incobrablesPeriodo(desde, hasta); }

    /** Total vendido por método de pago (fiado neto de devoluciones), sin contar anuladas. */
    public Map<String, Long> porMetodo(List<VentaResumen> ventas) {
        Map<String, Long> totales = new LinkedHashMap<>();
        for (String m : new String[]{"Efectivo", "Transferencia", "Tarjeta", "Fiado"}) totales.put(m, 0L);
        for (VentaResumen v : ventas)
            if (v.estado().equals("COMPLETADA")) totales.merge(v.metodo(), v.total(), Long::sum);
        return totales;
    }

    public long cobradoVentas(List<VentaResumen> ventas) {
        return ventas.stream().filter(v -> v.estado().equals("COMPLETADA") && !v.metodo().equals("Fiado"))
                .mapToLong(VentaResumen::total).sum();
    }

    public long vendidoFiado(List<VentaResumen> ventas) {
        return ventas.stream().filter(v -> v.estado().equals("COMPLETADA") && v.metodo().equals("Fiado"))
                .mapToLong(VentaResumen::total).sum();
    }

    public long gananciaCobrada(List<VentaResumen> ventas) {
        return ventas.stream().filter(v -> v.estado().equals("COMPLETADA") && !v.metodo().equals("Fiado"))
                .mapToLong(VentaResumen::ganancia).sum();
    }

    public long gananciaFiados(List<VentaResumen> ventas) {
        return ventas.stream().filter(v -> v.estado().equals("COMPLETADA") && v.metodo().equals("Fiado"))
                .mapToLong(VentaResumen::ganancia).sum();
    }

    public long ganancia(List<VentaResumen> ventas) {
        return ventas.stream().filter(v -> v.estado().equals("COMPLETADA"))
                .mapToLong(VentaResumen::ganancia).sum();
    }

    public void anular(long folio, String motivo) {
        if (motivo == null || motivo.isBlank()) throw new IllegalArgumentException("Escriba el motivo");
        repo.anular(folio, motivo.trim());
    }
}
