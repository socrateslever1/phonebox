#!/usr/bin/env python3
"""Local setup only: JDK 17, Python 3, authenticated GitHub CLI."""
import base64, getpass, hashlib, json, os, pathlib, subprocess, sys

REPO = "socrateslever1/phonebox"
ALIAS = "phonebox-release"
NAMES = ("PHONEBOX_KEYSTORE_BASE64", "PHONEBOX_STORE_PASSWORD", "PHONEBOX_KEY_ALIAS", "PHONEBOX_KEY_PASSWORD")
PIN = "PHONEBOX_SIGNING_CERT_SHA256"

def run(args, **kwargs):
    return subprocess.run(args, check=True, **kwargs)

def gh_json(*args):
    return json.loads(run(["gh", *args, "--repo", REPO, "--json", "name"], stdout=subprocess.PIPE).stdout)

def main():
    if len(sys.argv) != 2:
        raise SystemExit("Uso: python tools/setup-android-signing.py CAMINHO_PRIVADO/phonebox-release.p12")
    run(["gh", "auth", "status"])
    path = pathlib.Path(sys.argv[1]).expanduser().resolve()
    root = pathlib.Path(__file__).resolve().parents[1]
    if path == root or root in path.parents:
        raise SystemExit("A chave deve ficar fora do repositório Git.")
    existing = {x["name"] for x in gh_json("secret", "list")}
    variables = {x["name"] for x in gh_json("variable", "list")}
    if not path.exists() and (existing.intersection(NAMES) or PIN in variables):
        raise SystemExit("Assinatura já iniciada. Recupere a chave original.")
    password = getpass.getpass("Senha da chave (mínimo 16 caracteres): ")
    if len(password) < 16 or "\n" in password or "\r" in password:
        raise SystemExit("Senha inválida.")
    if password != getpass.getpass("Confirme a senha: "):
        raise SystemExit("Senhas diferentes.")
    env = dict(os.environ, PHONEBOX_LOCAL_PASSWORD=password)
    if not path.exists():
        path.parent.mkdir(mode=0o700, parents=True, exist_ok=True)
        old = os.umask(0o077)
        try:
            run(["keytool", "-genkeypair", "-keystore", str(path), "-storetype", "PKCS12", "-alias", ALIAS,
                 "-keyalg", "RSA", "-keysize", "4096", "-validity", "10000", "-dname", "CN=PhoneBox, O=PhoneBox BR, C=BR",
                 "-storepass:env", "PHONEBOX_LOCAL_PASSWORD", "-keypass:env", "PHONEBOX_LOCAL_PASSWORD"], env=env)
        finally:
            os.umask(old)
    der = run(["keytool", "-exportcert", "-keystore", str(path), "-alias", ALIAS,
               "-storepass:env", "PHONEBOX_LOCAL_PASSWORD"], env=env, stdout=subprocess.PIPE).stdout
    fingerprint = hashlib.sha256(der).hexdigest()
    print("SHA-256 do certificado:", fingerprint)
    if PIN in variables:
        actual = run(["gh", "variable", "get", PIN, "--repo", REPO], stdout=subprocess.PIPE, text=True).stdout.strip().replace(":", "").lower()
        if actual != fingerprint:
            raise SystemExit("Certificado diferente do registrado. Nenhum segredo alterado.")
    elif existing.intersection(NAMES):
        raise SystemExit("Secrets preexistentes sem certificado fixado. Verifique a identidade original.")
    print("Faça backup cifrado da chave e guarde a senha separadamente.")
    if input("Digite BACKUP para confirmar: ").strip() != "BACKUP":
        raise SystemExit("Nada enviado ao GitHub.")
    if PIN not in variables:
        run(["gh", "variable", "set", PIN, "--repo", REPO, "--body", fingerprint])
    values = (base64.b64encode(path.read_bytes()), password.encode(), ALIAS.encode(), password.encode())
    for name, value in zip(NAMES, values):
        run(["gh", "secret", "set", name, "--repo", REPO], input=value)
    print("Secrets configurados. Execute: gh workflow run android-release.yml --repo " + REPO + " --ref main")

if __name__ == "__main__":
    main()
