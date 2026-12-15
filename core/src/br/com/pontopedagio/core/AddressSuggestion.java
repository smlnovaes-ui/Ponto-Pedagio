package br.com.pontopedagio.core;

import java.util.List;
import java.util.Locale;
import java.util.Objects;

/**
 * A geocoder suggestion shown while the driver types an origin or destination.
 * A suggestion is not automatically an accepted address: the precision is kept
 * so the UI and route audit can distinguish a house, street, neighbourhood or
 * municipality reference.
 */
public record AddressSuggestion(
        String street,
        String number,
        String neighbourhood,
        String city,
        String uf,
        GeoRouteMatcher.Coordinate point,
        Precision precision,
        String source) {

    public enum Precision { ADDRESS, STREET, NEIGHBOURHOOD, CITY }

    public AddressSuggestion {
        for (String value : List.of(street, number, neighbourhood, city, uf, source)) {
            Objects.requireNonNull(value);
        }
        if (city.isBlank() || !uf.matches("[A-Z]{2}") || point == null || precision == null
                || !source.startsWith("https://")) {
            throw new IllegalArgumentException("Sugestão de endereço incompleta");
        }
        if (point.lat() < -34 || point.lat() > 6 || point.lon() < -74 || point.lon() > -28) {
            throw new IllegalArgumentException("Coordenada fora do Brasil");
        }
    }

    /** Text inserted into the field when the driver taps this suggestion. */
    public String input() {
        StringBuilder out = new StringBuilder();
        if (!street.isBlank()) {
            out.append(street);
            if (!number.isBlank()) out.append(" ").append(number);
            if (!neighbourhood.isBlank()) out.append(", ").append(neighbourhood);
            out.append(", ").append(city).append(" - ").append(uf);
        } else if (!neighbourhood.isBlank()) {
            out.append(neighbourhood).append(", ").append(city).append(" - ").append(uf);
        } else {
            out.append(city).append(" - ").append(uf);
        }
        return out.toString();
    }

    /** Compact label used in the dropdown; it never exposes the raw provider payload. */
    public String label() {
        return switch (precision) {
            case ADDRESS -> input();
            case STREET -> input() + " · referência de logradouro";
            case NEIGHBOURHOOD -> input() + " · referência de bairro";
            case CITY -> input() + " · referência de cidade";
        };
    }

    public boolean isExactHouse() { return precision == Precision.ADDRESS; }

    public String key() {
        return StatementGeography.normalize(input()) + "|" + String.format(Locale.ROOT, "%.6f,%.6f", point.lat(), point.lon());
    }
}
