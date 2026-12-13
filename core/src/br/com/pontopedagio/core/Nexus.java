package br.com.pontopedagio.core;

import java.util.*;

/** Deterministic orchestration. External adapters provide verified facts, never implicit guesses. */
public final class Nexus {
    private Nexus() {}
    public enum Field { APPOINTMENT, DATE, VEHICLE, DOCUMENT, RETURN, DEPARTURE, ROUTE, RETURN_ROUTE,
        RETURN_TIME, STAY, ASSOCIATION, GEOGRAPHY, TARIFF, POLICY, REVIEW, COMPANY, ASSISTANCE, ORIGIN, DESTINATION, CATEGORY }
    public enum Fact { MISSING, CONFIRMED, UNKNOWN, CONFLICT }
    public enum Document { UNDECIDED, COMPLETE, PARTIAL, NONE }
    public enum ReturnMode { UNDECIDED, DRIVING, TOWED, OTHER, NONE }
    public enum Status { QUESTION, PROCESS, WAITING, PREVIEW, READY }
    public record Question(String id, Field field, String prompt, List<String> options) {
        public Question { options=List.copyOf(options); }
    }
    public record Next(Status status, Question question, String message, long revision) {}
    public static final class Session {
        private final EnumMap<Field,Fact> facts=new EnumMap<>(Field.class);
        private Document document=Document.UNDECIDED;
        private ReturnMode returnMode=ReturnMode.UNDECIDED;
        private boolean reconstructionNeeded, returnClockNeeded, separateReturnRouteNeeded;
        private boolean researchDone, associationDone, reconciliationPending;
        private boolean intakeDetails;
        public void requireIntakeDetails(){if(!intakeDetails){intakeDetails=true;changed();}}
        private long revision, approved=-1;
        public Fact fact(Field field){return facts.getOrDefault(field,Fact.MISSING);}
        public long revision(){return revision;}
        private void changed(){revision++; approved=-1;}
        public void set(Field field,Fact value){
            Objects.requireNonNull(field);Objects.requireNonNull(value);
            if(field==Field.DOCUMENT || field==Field.RETURN)throw new IllegalArgumentException("Use escolha tipada");
            if(fact(field)==value)return;
            facts.put(field,value);
            if(EnumSet.of(Field.APPOINTMENT,Field.DATE,Field.VEHICLE,Field.COMPANY,Field.ASSISTANCE,Field.ORIGIN,Field.DESTINATION,Field.CATEGORY,Field.REVIEW,Field.ROUTE,Field.RETURN_ROUTE,Field.DEPARTURE,Field.RETURN_TIME,Field.STAY).contains(field)){
                researchDone=false; associationDone=false;
                facts.remove(Field.ASSOCIATION); facts.remove(Field.GEOGRAPHY); facts.remove(Field.TARIFF);
                if(field==Field.APPOINTMENT)facts.remove(Field.POLICY);
            }
            changed();
        }
        public void document(Document value){
            Objects.requireNonNull(value);
            if(document==value)return;
            if(document==Document.NONE && (value==Document.COMPLETE || value==Document.PARTIAL))reconciliationPending=true;
            document=value;
            if(value==Document.COMPLETE){reconstructionNeeded=false;returnClockNeeded=false;separateReturnRouteNeeded=false;}
            facts.put(Field.DOCUMENT,value==Document.UNDECIDED?Fact.MISSING:Fact.CONFIRMED);
            researchDone=false;associationDone=false;facts.remove(Field.ASSOCIATION);facts.remove(Field.GEOGRAPHY);facts.remove(Field.TARIFF);changed();
        }
        public void returnMode(ReturnMode value){
            Objects.requireNonNull(value);if(returnMode==value)return;
            returnMode=value;facts.put(Field.RETURN,value==ReturnMode.UNDECIDED?Fact.MISSING:Fact.CONFIRMED);
            researchDone=false;associationDone=false;facts.remove(Field.ASSOCIATION);facts.remove(Field.GEOGRAPHY);facts.remove(Field.TARIFF);changed();
        }
        public void unknownReturn(){returnMode=ReturnMode.UNDECIDED;facts.put(Field.RETURN,Fact.UNKNOWN);researchDone=false;associationDone=false;facts.remove(Field.ASSOCIATION);facts.remove(Field.GEOGRAPHY);facts.remove(Field.TARIFF);changed();}
        /** For changed content with unchanged fact status (e.g. corrected confirmed date). */
        public void contentChanged(Field field){
            Objects.requireNonNull(field);
            if(EnumSet.of(Field.APPOINTMENT,Field.DATE,Field.VEHICLE,Field.COMPANY,Field.ASSISTANCE,Field.ORIGIN,Field.DESTINATION,Field.CATEGORY,Field.REVIEW,Field.DOCUMENT,Field.RETURN,Field.ROUTE,Field.RETURN_ROUTE,Field.DEPARTURE,Field.RETURN_TIME,Field.STAY).contains(field)){researchDone=false;associationDone=false;facts.remove(Field.ASSOCIATION);facts.remove(Field.GEOGRAPHY);facts.remove(Field.TARIFF);if(field==Field.APPOINTMENT)facts.remove(Field.POLICY);}
            changed();
        }
        public void needsReconstruction(boolean required,boolean returnClock,boolean separateRoute){
            if(reconstructionNeeded==required && returnClockNeeded==returnClock && separateReturnRouteNeeded==separateRoute)return;
            reconstructionNeeded=required;returnClockNeeded=returnClock;separateReturnRouteNeeded=separateRoute;researchDone=false;associationDone=false;facts.remove(Field.ASSOCIATION);facts.remove(Field.GEOGRAPHY);facts.remove(Field.TARIFF);changed();
        }
        public boolean researchCompleted(long expectedRevision){if(expectedRevision!=revision)return false;researchCompleted();return true;}
        public void researchCompleted(){researchDone=true;changed();}
        public boolean associationCompleted(long expectedRevision){if(expectedRevision!=revision)return false;associationCompleted();return true;}
        public void associationCompleted(){associationDone=true;reconciliationPending=false;changed();}
        public boolean approve(long expectedRevision){
            if(expectedRevision!=revision || next(this).status()!=Status.PREVIEW)return false;
            approved=revision;return true;
        }
        public boolean canIssue(){return approved==revision && next(this).status()==Status.READY;}
    }
    static Question q(String id,Field f,String text,String... options){return new Question(id,f,text,List.of(options));}
    private static Next result(Session s,Status status,Question q,String message){return new Next(status,q,message,s.revision);}
    private static Next ask(Session s,Question q){
        Fact v=s.fact(q.field());
        if(v==Fact.CONFIRMED)return null;
        if(v==Fact.UNKNOWN)return result(s,Status.WAITING,null,"Pendência: "+q.prompt()+" — guardar rascunho ou complementar evidência.");
        if(v==Fact.CONFLICT)return result(s,Status.QUESTION,q,"Informações conflitantes: confirmar antes de prosseguir.");
        return result(s,Status.QUESTION,q,q.prompt());
    }
    public static Next next(Session s){
        Next n;
        if((n=ask(s,q("Q02",Field.APPOINTMENT,"Envie a mensagem de acionamento.","Colar","Anexar","Enviar depois")))!=null)return n;
        if(s.intakeDetails){
            if((n=ask(s,q("Q04",Field.REVIEW,"Confira os dados identificados no chamado.","Confirmar dados","Corrigir mensagem")))!=null)return n;
            if((n=ask(s,q("Q05",Field.COMPANY,"Qual empresa contratou o atendimento?","Informar","Não lembro")))!=null)return n;
            if((n=ask(s,q("Q07",Field.ASSISTANCE,"Qual o número da assistência?","Informar","Não consta")))!=null)return n;
            if((n=ask(s,q("Q10",Field.ORIGIN,"Qual é o endereço de origem do atendimento?","Informar","Não sei")))!=null)return n;
            if((n=ask(s,q("Q11",Field.DESTINATION,"Qual é o endereço de destino?","Informar","Não sei")))!=null)return n;
        }
        if(s.intakeDetails && (n=ask(s,q("Q15",Field.DOCUMENT,"Possui extrato ou comprovante?","Completo","Parcial","Não tenho")))!=null)return n;
        if((n=ask(s,q("Q08",Field.DATE,"Em qual dia ocorreu o atendimento?","Hoje","Ontem","Calendário","Não lembro")))!=null)return n;
        if(!s.intakeDetails && (n=ask(s,q("Q15",Field.DOCUMENT,"Possui extrato ou comprovante?","Completo","Parcial","Não tenho")))!=null)return n;
        if((n=ask(s,q("Q18",Field.VEHICLE,"Qual veículo você utilizou?","Confirmar veículo identificado","Outro veículo","Não sei")))!=null)return n;
        if(s.intakeDetails && (n=ask(s,q("Q20",Field.CATEGORY,"Qual a categoria do veículo das passagens?","Passeio (2 eixos)","Moto","Utilitário","Caminhão / ônibus","Não sei")))!=null)return n;
        boolean reconstruct=s.document==Document.NONE || s.reconstructionNeeded;
        if(reconstruct){
            if((n=ask(s,q("Q24",Field.RETURN,"Como você retornou?","Dirigindo","Embarcado no guincho","Outro meio","Sem retorno","Não lembro")))!=null)return n;
            if((n=ask(s,q("Q25",Field.DEPARTURE,"Quando saiu da origem do atendimento?","Informar hora","Aproximadamente","Não lembro")))!=null)return n;
            if((n=ask(s,q("Q26",Field.ROUTE,"Qual percurso realizou?","Selecionar rota","Outro percurso","Não lembro")))!=null)return n;
            if(s.returnMode==ReturnMode.DRIVING){
                if(s.separateReturnRouteNeeded && (n=ask(s,q("Q27",Field.RETURN_ROUTE,"Voltou pelo mesmo caminho?","Sim","Outro percurso","Não lembro")))!=null)return n;
                if(s.returnClockNeeded && s.fact(Field.RETURN_TIME)!=Fact.CONFIRMED){
                    if(s.fact(Field.RETURN_TIME)!=Fact.UNKNOWN && (n=ask(s,q("Q32",Field.RETURN_TIME,"Quando iniciou o retorno?","Informar hora","Aproximadamente","Não lembro")))!=null)return n;
                    if((n=ask(s,q("Q33",Field.STAY,"Quanto tempo ficou no destino?","15 minutos","30 minutos","45 minutos","1 hora","Outro período","Não lembro")))!=null)return n;
                }
            }
        }
        if(!s.associationDone || s.reconciliationPending)return result(s,Status.PROCESS,null,"Associar registros e reconciliar evidências.");
        if((n=ask(s,q("Q35",Field.ASSOCIATION,"Confirma a associação das passagens?","Confirmar seleção","Corrigir","Não sei")))!=null)return n;
        if(!s.researchDone)return result(s,Status.PROCESS,null,"Pesquisar praças e tarifas oficiais vigentes.");
        if((n=ask(s,q("Q39",Field.GEOGRAPHY,"Confirma a identificação das praças?","Confirmar evidência","Aceitar hipótese identificada","Não sei")))!=null)return n;
        if(s.fact(Field.TARIFF)!=Fact.CONFIRMED)return result(s,Status.WAITING,null,"Tarifas oficiais pendentes; tentar pesquisa novamente.");
        if((n=ask(s,q("Q43",Field.POLICY,"A política de reembolso é conhecida?","Confirmar política","Não sei")))!=null)return n;
        if(s.approved==s.revision)return result(s,Status.READY,null,"Prévia aprovada; emissão autorizada.");
        return result(s,Status.PREVIEW,null,"Apresentar prévia para aprovação explícita.");
    }
}
