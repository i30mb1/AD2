"""Generate a local, ephemeral signing identity for the Android integration test."""
import base64
import os
import subprocess
import tempfile
from pathlib import Path
import catalog

out = catalog.ROOT / 'build/catalog-test'
out.mkdir(parents=True, exist_ok=True)
package = catalog.build(out, '7.42a', 1)
(out / 'payload.json').write_bytes(catalog.encode(package))
private = subprocess.check_output(['openssl', 'ecparam', '-name', 'prime256v1', '-genkey', '-noout'])
public = subprocess.run(['openssl', 'pkey', '-pubout', '-outform', 'DER'], input=private,
                        stdout=subprocess.PIPE, check=True).stdout
(out / 'test-public.der').write_bytes(public)
with tempfile.TemporaryDirectory() as tmp:
    catalog.PUBLIC_KEY = Path(tmp) / 'catalog.xml'
    key = base64.b64encode(public).decode()
    catalog.PUBLIC_KEY.write_text(f'<resources><string name="catalog_public_key">{key}</string></resources>')
    os.environ['AD2_CATALOG_PRIVATE_KEY'] = private.decode()
    catalog.sign(out)
print(package)
