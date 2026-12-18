package br.com.pontopedagio.core;

import java.util.*;

/** Contract examples. A matching case does not certify a travelled route. */
public final class ReferenceCases {
 private ReferenceCases(){}
 public record Case(String name,String road,String uf,int km,String concession,FundamentalBase.Rule rule,String test){}
 public static final List<Case> CASES=List.of(
  new Case("Moreira César","BR-116","SP",86900,"",FundamentalBase.Rule.FIXED,"TollRouteSimulatorTest"),
  new Case("Mogi P2A","SP-088","SP",41600,"novo litoral",FundamentalBase.Rule.SECTION,"TariffReconciliationTest"),
  new Case("Mogi P2A sentido sul","SP-088","SP",40800,"novo litoral",FundamentalBase.Rule.SECTION,"TariffReconciliationTest"),
  new Case("Nova 381 João Monlevade","BR-381","MG",345270,"nova 381",FundamentalBase.Rule.FIXED,"NationalCoverageEvidenceTest"),
  new Case("Rio-Santos Itaguaí","BR-101","RJ",414900,"riosp",FundamentalBase.Rule.TIME_WINDOW,"OfficialDutraFreeFlowTest"),
  new Case("Rio-Santos Mangaratiba","BR-101","RJ",447300,"riosp",FundamentalBase.Rule.TIME_WINDOW,"OfficialDutraFreeFlowTest"),
  new Case("Rio-Santos Paraty","BR-101","RJ",538500,"riosp",FundamentalBase.Rule.TIME_WINDOW,"OfficialDutraFreeFlowTest"));
 public static boolean matches(NationalTollCatalog.Toll t){
  return CASES.stream().anyMatch(c->c.road().equals(t.road())&&c.uf().equals(t.uf())&&c.km()==t.kmMeters()&&
   (c.concession().isEmpty()&&NationalPlazaCatalog.norm(t.name()).contains("moreira_cesar")||
    !c.concession().isEmpty()&&NationalPlazaCatalog.norm(t.concession()).replace('_',' ').contains(c.concession())));
 }
}
