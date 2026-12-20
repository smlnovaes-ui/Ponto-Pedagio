"""Create a local SearXNG configuration without overwriting an existing secret."""
from pathlib import Path
import secrets

path = Path(__file__).with_name("settings.yml")
with path.open("x", encoding="utf-8") as config:
    config.write(
        "use_default_settings: true\n"
        "search:\n  formats:\n    - html\n    - json\n"
        "server:\n  secret_key: \"" + secrets.token_hex(32) + "\"\n"
        "  bind_address: 0.0.0.0\n  port: 8080\n"
        "  limiter: false\n  public_instance: false\n"
    )
print("Configuração local criada.")
