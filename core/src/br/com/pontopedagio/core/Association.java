package br.com.pontopedagio.core;
import java.time.LocalDateTime;
import java.util.*;

public final class Association {
    private Association() {}
    public enum Status { COMPATIVEL, DUVIDOSA, INCOMPATIVEL }
    public record Passage(String id, String plate, LocalDateTime occurredAt, String plazaId, String direction, long debitCents) {
        public Passage { if(id==null || id.isBlank() || debitCents<0) throw new IllegalArgumentException("Registro inválido"); }
    }
    public record RoutePoint(String plazaId, String direction) {}
    public record Appointment(String id, String plate, LocalDateTime start, LocalDateTime end, Set<RoutePoint> route) {
        public Appointment { if(id==null || id.isBlank() || (start!=null && end!=null && end.isBefore(start))) throw new IllegalArgumentException("Atendimento inválido"); route=Set.copyOf(route); }
    }
    public record Decision(Status status, String reason) {}
    private static boolean missing(String s) {return s==null || s.isBlank();}
    private static String plate(String s) {return missing(s)?"":s.replaceAll("[^a-zA-Z0-9]","").toUpperCase(Locale.ROOT);}
    public static Decision evaluate(Passage p, Appointment a, Map<String,String> assignments) {
        String owner=assignments.get(p.id());
        if(owner!=null && !owner.equals(a.id())) return new Decision(Status.INCOMPATIVEL,"Já associada a outro atendimento");
        String pp=plate(p.plate()), ap=plate(a.plate());
        if(pp.length()==7 && ap.length()==7 && !pp.equals(ap)) return new Decision(Status.INCOMPATIVEL,"Outro veículo");
        if(p.occurredAt()!=null && ((a.start()!=null && p.occurredAt().isBefore(a.start())) || (a.end()!=null && p.occurredAt().isAfter(a.end())))) return new Decision(Status.INCOMPATIVEL,"Fora da janela confirmada");
        if(pp.length()!=7 || ap.length()!=7 || p.occurredAt()==null || a.start()==null || a.end()==null || missing(p.plazaId()) || missing(p.direction()) || a.route().isEmpty())
            return new Decision(Status.DUVIDOSA,"Informações insuficientes");
        if(!a.route().contains(new RoutePoint(p.plazaId(),p.direction()))) return new Decision(Status.DUVIDOSA,"Praça ou sentido não confirmado na rota");
        return new Decision(Status.COMPATIVEL,"Placa, janela e rota compatíveis; revisar sequência e confirmar");
    }
    public static long totalOfficial(Map<String,Long> validatedCents, Set<String> approvedIds) {
        long total=0;
        for(String id:approvedIds) {
            Long value=validatedCents.get(id);
            if(value==null || value<0) throw new IllegalStateException("Tarifa não validada: "+id);
            total=Math.addExact(total,value);
        }
        return total;
    }
}
