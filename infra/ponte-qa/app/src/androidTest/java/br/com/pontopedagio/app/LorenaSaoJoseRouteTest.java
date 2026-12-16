package br.com.pontopedagio.app;

import androidx.test.platform.app.InstrumentationRegistry;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import br.com.pontopedagio.core.*;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.text.Normalizer;
import java.time.Instant;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import static org.junit.Assert.*;

/**
 * Stage-one Android QA: two public locations -> local route -> one physical toll plaza.
 * This test deliberately stops before tariff approval and PDF emission.
 */
@RunWith(AndroidJUnit4.class)
public final class LorenaSaoJoseRouteTest {
    private static final String ROUTE_FILE = "lorena-sjc-route.txt";

    private static Intake input() {
        var i = new Intake();
        i.answer(Nexus.Field.APPOINTMENT,
                "Panda Guinchos\n" +
                "CIA: 4\n" +
                "Ass: 53785899/2\n" +
                "Data: 03/12/2026\n" +
                "Aceite: 15:30\n" +
                "Prévia: 40 min\n" +
                "Veículo: Celta\n" +
                "Placa: FPI\n" +
                "Origem: Avenida Tiradentes, 1007, Ponte Nova, Lorena - SP\n" +
                "Destino: Rua das Chácaras, 615, Jardim Oriente, São José dos Campos - SP");
        i.answer(Nexus.Field.REVIEW, "Confirmar dados");

        // Exercise the real questionnaire instead of constructing an artificial route state.
        for (int n = 0; n < 20; n++) {
            var question = i.next().question();
            if (question == null) break;
            String answer = switch (question.field()) {
                case DOCUMENT -> "Não tenho";
                case DATE -> "2026-12-03";
                case VEHICLE -> "Celta FPI";
                case CATEGORY -> MoreiraRoundTrip.CATEGORY;
                case RETURN -> "Dirigindo";
                case DEPARTURE -> "08:30";
                case ROUTE -> "Não lembro";
                case RETURN_ROUTE -> "Sim";
                case RETURN_TIME -> "19:00";
                case STAY -> "30";
                default -> null;
            };
            if (answer == null) break;
            // A rota pode ser desconhecida no chamado; a confirmação vem da pesquisa geométrica.
            i.answer(question.field(), answer);
        }
        // Without an extract, departure is derived from acceptance plus preview: 15:30 + 1 h = 16:30.
        // Return time remains an explicit questionnaire answer.
        assertEquals("~16:30", i.value(Nexus.Field.DEPARTURE));
        assertEquals("19:00", i.value(Nexus.Field.RETURN_TIME));
        assertEquals("Não tenho", i.value(Nexus.Field.DOCUMENT));
        assertEquals("Dirigindo", i.value(Nexus.Field.RETURN));
        assertTrue("O caso não corresponde aos dois locais do teste", MoreiraRoundTrip.supports(i));
        return i;
    }

    private static NationalPlazaCatalog.Catalog catalog(File files) throws Exception {
        File dir = new File(files, "official-capture");
        File manifestFile = new File(dir, "manifest.json");
        File jsonFile = new File(dir, "catalog.json");
        if (manifestFile.isFile() && jsonFile.isFile()) {
            var manifest = new JSONObject(new String(Files.readAllBytes(manifestFile.toPath()), StandardCharsets.UTF_8));
            if (manifest.optBoolean("complete", false)) {
                return NationalPlazaCatalog.parseOfficialJson(
                        new String(Files.readAllBytes(jsonFile.toPath()), StandardCharsets.UTF_8),
                        Instant.parse(manifest.getString("captured_at")));
            }
        }
        return NationalPlazaCatalog.fetch();
    }

    private static String physicalIdentity(NationalPlazaCatalog.Plaza p) {
        return p.road() + "|" + p.uf() + "|" + p.kmMeters() + "|" +
                normalize(p.municipality()) + "|" + normalize(p.concession());
    }

    private static String normalize(String value) {
        return Normalizer.normalize(value, Normalizer.Form.NFD).replaceAll("\\p{M}", "")
                .strip().toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "_")
                .replaceAll("^_|_$", "");
    }

    private static void assertOnlyMoreira(OpenRouting.Geometry route,
                                          NationalPlazaCatalog.Catalog catalog,
                                          String label,
                                          StringBuilder report) {
        assertTrue(label + " sem praça candidata", route.distanceMeters() > 80_000);
        var candidates = RouteCorridor.discover(route, catalog, MoreiraRoundTrip.DAY, 150);
        assertFalse(label + " não encontrou praça no corredor", candidates.isEmpty());

        Set<String> physical = new LinkedHashSet<>();
        for (var candidate : candidates) {
            var p = candidate.plaza();
            physical.add(physicalIdentity(p));
            report.append(label).append(" praça=").append(p.name())
                    .append(" rodovia=").append(p.road())
                    .append(" km=").append(p.kmMeters())
                    .append(" município=").append(p.municipality())
                    .append(" sentido=").append(p.direction())
                    .append(" concessionária=").append(p.concession()).append('\n');
            assertTrue(label + " praça diferente de Moreira César",
                    normalize(p.name()).contains("moreira_cesar"));
            assertEquals(label + " rodovia incorreta", "BR-116", p.road());
            assertEquals(label + " UF incorreta", "SP", p.uf());
            // A base ANTT pode arredondar a posição publicada para o km inteiro mais próximo.
            // A identidade da praça continua sendo validada; aceitamos somente a diferença de 100 m.
            assertTrue(label + " km fora da referência oficial P06",
                    Math.abs(p.kmMeters() - 86_900) <= 100);
            assertEquals(label + " município incorreto", "pindamonhangaba",
                    normalize(p.municipality()));
            assertEquals(label + " concessionária incorreta", "riosp",
                    normalize(p.concession()));
        }
        assertEquals(label + " encontrou mais de uma praça física", 1, physical.size());
    }

    @Test
    public void twoLocationsFindMoreiraInBothDirections() throws Exception {
        var context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        var report = new StringBuilder("QA rota Lorena-São José dos Campos; sem tarifa e sem PDF.\n");
        var intake = input();
        var request = intake.beginRouteResearch();

        try (var local = new MoreiraAndroid(context)) {
            var trip = local.routes(request);
            assertTrue("A rota de ida não foi aceita", intake.acceptRoundTrip(request, trip));
            assertEquals(RouteWorkflow.Status.ROUTE_CANDIDATES, trip.outbound().status());
            assertEquals(RouteWorkflow.Status.ROUTE_CANDIDATES, trip.inbound().status());
            assertFalse("Ida sem alternativa", trip.outbound().alternatives().isEmpty());
            assertFalse("Volta sem alternativa", trip.inbound().alternatives().isEmpty());

            var ida = trip.outbound().alternatives().get(0);
            var volta = trip.inbound().alternatives().get(0);
            assertTrue("Distância de ida incompatível", ida.distanceMeters() > 80_000 && ida.distanceMeters() < 140_000);
            assertTrue("Distância de volta incompatível", volta.distanceMeters() > 80_000 && volta.distanceMeters() < 140_000);
            assertTrue("Duração de ida inválida", ida.durationSeconds() > 0);
            assertTrue("Duração de volta inválida", volta.durationSeconds() > 0);

            var catalog = catalog(context.getFilesDir());
            assertOnlyMoreira(ida, catalog, "IDA", report);
            assertOnlyMoreira(volta, catalog, "VOLTA", report);

            intake.chooseRouteHypothesis(0);
            intake.chooseReturnHypothesis(0);
            var tariff = local.research(intake, new Extractor.Statement("", List.of(), List.of()),
                    catalog, MoreiraRoundTrip::https);
            assertEquals("A tarifa deve aparecer nos dois sentidos", 2, tariff.rows().size());
            assertTrue("P06 sem tarifa oficial validada",
                    tariff.rows().stream().allMatch(row -> row.gate().officialCents() == 1710));
            report.append("HORARIO QA PASS aceite=15:30 previa=40 min saida=16:30 regra=aceite+1h\n");
            report.append("TARIFA QA PASS P06 Moreira César ida=R$17,10 volta=R$17,10; PDF não emitido.\n");
            assertFalse("O teste de rota não pode emitir PDF", intake.metrics().pdfGenerated());
            report.append("ROUTE QA PASS Lorena-SJC ida=BR-116/P06 volta=BR-116/P06 " )
                    .append("distancia_ida_km=").append(String.format(Locale.ROOT, "%.1f", ida.distanceMeters() / 1000.0))
                    .append(" distancia_volta_km=").append(String.format(Locale.ROOT, "%.1f", volta.distanceMeters() / 1000.0))
                    .append(" pdf=nao_emitido\n");
        }

        Files.write(new File(context.getFilesDir(), ROUTE_FILE).toPath(), report.toString().getBytes(StandardCharsets.UTF_8));
        System.out.println(report);
    }
}
