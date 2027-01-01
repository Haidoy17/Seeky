# Dependências

O inventário completo, com versão, licença e SHA-256, está em [sbom.cdx.json](sbom.cdx.json) (CycloneDX 1.5). Gera-se com `python3 tools/sbom.py`;
`tools/run_tests.py` falha se não corresponder ao que vai dentro da aplicação.

## Falhas conhecidas, procuradas a 1 de Janeiro de 2027

A procura foi feita à mão, na Internet. As bases OSV e GitHub Advisories não eram acessíveis neste ambiente, portanto **isto não substitui uma análise automática**.

| Componente | Falha | Resultado |
|---|---|---|
| SQLite (Windows, em sqlite-jdbc 3.46.1.3) | CVE-2025-6965, corrigida no SQLite 3.50.2 | Actualizado para sqlite-jdbc 3.53.4.0 |
| Commons Lang 3.17.0 | CVE-2025-48924, corrigida na 3.18.0 | Actualizado para 3.18.0 |
| PDFBox 2.0.32 (Windows) | CVE-2026-23907 e CVE-2026-33929, só nos exemplos, que não vão no Seeky | Actualizado à mesma para 2.0.37 |
| libpng, dentro do Tesseract4Android 4.8.0 | CVE-2025-64720 e CVE-2025-65018, corrigidas na 1.6.51 | **Por confirmar.** A biblioteca vem compilada pelo autor e a fonte não era acessível. O Seeky entrega ao OCR imagens já descodificadas pelo Android, o que reduz a exposição |
| PDFBox para Android 2.0.27 | Nenhuma encontrada que se aplique | Sem versão mais nova conhecida |
| Commons Compress, IO e Codec, XZ, Bouncy Castle, org.json | Nenhuma encontrada na procura feita | Repetir com uma ferramenta automática |

O SQLite do Android é o do próprio telemóvel e actualiza-se com o sistema.
