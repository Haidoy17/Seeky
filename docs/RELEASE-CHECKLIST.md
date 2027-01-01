# Antes de publicar

## Em cada versão

- [ ] `tools/run_tests.py`, testes Android, autoteste do Windows e Lint sem falhas
- [ ] `docs/sbom.cdx.json` actualizado e procura de falhas conhecidas repetida
- [ ] Versão, novidades, `CHANGELOG.md`, `docs/RELEASE_NOTES.md` e `entrega/notas.txt` actualizados
- [ ] `entrega/online.json` e `entrega/seeky-ia.json` desligados, salvo autorização
- [ ] Ramo `claude/publicar-v<versão>`: o GitHub compila, assina e confere
- [ ] APK: identidade `mz.bam.seeky.v51`, versão certa e certificado `6a5f4caa…efb6cef`
- [ ] Windows: `update.json` com assinatura válida e SHA-256 igual ao do pacote
- [ ] O merge é feito pelo proprietário. Só então chega a quem usa

## Critérios da secção 15 do plano — estado na 5.108.0

| Critério | Estado |
|---|---|
| Acesso às notas privadas corrigido | Sim. **Cifra em repouso: não** (SEG-03) |
| Actualizações do Windows autenticadas | Sim. Instalar e recuperar num Windows real: **não** |
| Cópias completas, cifradas e autenticadas | Sim, com palavra-passe |
| Emparelhamento e limites do servidor | Sim. Revisão independente: **não** |
| IA protegida antes de activar | Desligada. Falta autenticação |
| Correcções do organizador de PDF | Sim |
| Limites de recursos nos fluxos críticos | Sim. Pico de memória **não medido** |
| Dependências auditadas | À mão. Ferramenta automática: **não** |
| Testes de segurança, migração e falhas | Sim, sintéticos |
| Testes em aparelhos Android reais | **Não** |
| Instalador do Windows assinado e testado | **Não** (sem certificado Authenticode) |
| Acessibilidade e desempenho revistos | **Não** |
| Assinatura, identidade e dados preservados | Identidade e chave iguais; actualização por cima **não ensaiada** num telemóvel |

**Conclusão:** candidato não certificado. Pode servir de actualização de segurança para quem já usa o Seeky; não deve ser apresentado como versão comercial estável
enquanto houver linhas com «não».
