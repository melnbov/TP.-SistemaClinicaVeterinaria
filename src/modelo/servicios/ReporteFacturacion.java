package modelo.servicios;

import modelo.entidades.EstadoFactura;
import modelo.entidades.Factura;

import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Reporte de facturación e ingresos de un período (por fecha de emisión de la factura).
 * Separa lo cobrado (con detalle por medio de pago), lo pendiente de cobro y lo anulado.
 * Es un nuevo {@link Reporte}: se agregó sin modificar ninguna clase existente del modelo.
 */
public class ReporteFacturacion implements Reporte {
    private final List<Factura> facturas;
    private final LocalDate desde;   // null = sin límite inferior
    private final LocalDate hasta;   // null = sin límite superior

    public ReporteFacturacion(List<Factura> facturas, LocalDate desde, LocalDate hasta) {
        if (facturas == null) throw new IllegalArgumentException("Facturas obligatorias");
        if (desde != null && hasta != null && desde.isAfter(hasta))
            throw new IllegalArgumentException("La fecha 'desde' no puede ser posterior a 'hasta'");
        this.facturas = List.copyOf(facturas);
        this.desde = desde;
        this.hasta = hasta;
    }

    private boolean enPeriodo(Factura f) {
        return (desde == null || !f.getFecha().isBefore(desde))
                && (hasta == null || !f.getFecha().isAfter(hasta));
    }

    @Override
    public String generarReporte() {
        int cobradas = 0, pendientes = 0, anuladas = 0, total = 0;
        double montoCobrado = 0, montoPendiente = 0, montoAnulado = 0;
        Map<String, double[]> porMedio = new LinkedHashMap<>(); // nombre -> {cantidad, monto}

        for (Factura f : facturas) {
            if (!enPeriodo(f)) continue;
            total++;
            if (f.getEstado() == EstadoFactura.PAGADA) {
                cobradas++;
                montoCobrado += f.getPago().getImporte();
                double[] acum = porMedio.computeIfAbsent(f.getPago().getMedioPago().getNombre(), k -> new double[2]);
                acum[0]++;
                acum[1] += f.getPago().getImporte();
            } else if (f.getEstado() == EstadoFactura.EMITIDA) {
                pendientes++;
                montoPendiente += f.calcularTotal(f.getPlanSalud()); // total con plan, antes de elegir medio de pago
            } else {
                anuladas++;
                montoAnulado += f.getNotaCredito().getImporte();
            }
        }

        StringBuilder s = new StringBuilder("REPORTE DE FACTURACIÓN\n");
        s.append("Período: ").append(desde == null ? "sin límite" : desde)
                .append(" a ").append(hasta == null ? "sin límite" : hasta).append('\n');
        s.append("Facturas emitidas en el período: ").append(total).append("\n\n");
        s.append(String.format("Cobrado:   %d facturas - $%,.2f%n", cobradas, montoCobrado));
        for (Map.Entry<String, double[]> e : porMedio.entrySet())
            s.append(String.format("   %-9s %d facturas - $%,.2f%n", e.getKey(), (int) e.getValue()[0], e.getValue()[1]));
        s.append(String.format("Pendiente: %d facturas - $%,.2f (estimado, según el medio de pago que elija)%n", pendientes, montoPendiente));
        s.append(String.format("Anulado:   %d facturas - $%,.2f (notas de crédito)%n", anuladas, montoAnulado));
        s.append(String.format("%nINGRESO NETO (cobrado): $%,.2f%n", montoCobrado));
        return s.toString();
    }
}