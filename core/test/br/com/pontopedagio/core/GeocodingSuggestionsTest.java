package br.com.pontopedagio.core;

import java.net.URI;
import java.util.List;

/** Deterministic contract for the progressive address dropdown. */
public final class GeocodingSuggestionsTest {
    static int checks;
    static void ok(boolean value) { if (!value) throw new AssertionError("check " + checks); checks++; }

    public static void main(String[] args) {
        URI source = URI.create("https://maps.qa.example");
        String json = "["
                + "{\"lat\":\"-22.8165\",\"lon\":\"-45.1912\",\"address\":{"
                + "\"road\":\"Avenida Marechal Teixeira Lott\",\"house_number\":\"123\","
                + "\"neighbourhood\":\"Centro\",\"city\":\"Guaratinguetá\","
                + "\"ISO3166-2-lvl4\":\"BR-SP\",\"country_code\":\"br\"}},"
                + "{\"lat\":\"-22.8160\",\"lon\":\"-45.1910\",\"address\":{"
                + "\"city\":\"Guaratinguetá\",\"ISO3166-2-lvl4\":\"BR-SP\",\"country_code\":\"br\"}},"
                + "{\"lat\":\"-22.9000\",\"lon\":\"-43.2000\",\"address\":{"
                + "\"city\":\"Rio de Janeiro\",\"ISO3166-2-lvl4\":\"BR-RJ\",\"country_code\":\"br\"}},"
                + "{\"lat\":\"40.7000\",\"lon\":\"-74.0000\",\"address\":{"
                + "\"city\":\"New York\",\"ISO3166-2-lvl4\":\"US-NY\",\"country_code\":\"us\"}}]";
        var list = GeocodingClient.parseSuggestions(source, json);
        ok(list.size() == 3);
        var house = list.get(0);
        ok(house.precision() == AddressSuggestion.Precision.ADDRESS);
        ok(house.input().equals("Avenida Marechal Teixeira Lott 123, Centro, Guaratinguetá - SP"));
        ok(house.label().contains("Guaratinguetá") && house.label().contains("Centro"));
        ok(house.isExactHouse());
        var city = list.get(1);
        ok(city.precision() == AddressSuggestion.Precision.CITY);
        ok(city.input().equals("Guaratinguetá - SP"));
        ok(city.label().contains("referência de cidade"));
        ok(!city.isExactHouse());

        URI request = GeocodingClient.suggestionRequest(source, "Guarati");
        ok(request.toString().contains("q=Guarati%2C+Brasil"));
        ok(request.toString().contains("addressdetails=1") && request.toString().contains("limit=8"));
        var fetched = GeocodingClient.suggest(source, "Guarati", uri -> json);
        ok(fetched.size() == 3);
        ok(GeocodingClient.suggest(source, "ab", uri -> json).isEmpty());
        ok(GeocodingClient.suggest(URI.create("http://maps.qa.example"), "Guarati", uri -> json).isEmpty());
        System.out.println(checks + " verificações de autocomplete e precisão de endereço aprovadas");
    }
}
