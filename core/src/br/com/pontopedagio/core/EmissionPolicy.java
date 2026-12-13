package br.com.pontopedagio.core;
/** Production emission requires a current validated network as well as the existing approval gate. */
public final class EmissionPolicy {
 private EmissionPolicy(){}
 public static void requireOnline(boolean validated){if(!validated)throw new IllegalStateException("Sem conexão validada. Conecte-se ao Wi-Fi ou aos dados móveis.");}
}
