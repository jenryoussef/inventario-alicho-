package inventario.servicio;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;

public final class Fechas {
    public static LocalDate leer(String texto) {
        try {
            return LocalDate.parse(texto.trim());
        } catch (DateTimeParseException e) {
            throw new IllegalArgumentException("Fecha: use el formato 2026-12-31");
        }
    }
}
