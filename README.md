# Minecraft AI Super Resolution (Forge 1.8.9)

Mod client-side que renderiza o **mundo 3D** em resolução interna menor e reconstrói a imagem na
resolução nativa com um upscaler espacial em GLSL. HUD, inventário, chat, menus e texto continuam
sempre em resolução nativa. Sem IA/ML externa, sem downloads, sem dependências extras.

> Upscaling espacial **não recupera detalhes que não foram renderizados**. O mod reduz a carga da GPU
> e preserva ao máximo a qualidade percebida; não faz milagres. Se o gargalo for a CPU, o FPS quase não muda.

## Como instalar
1. Faça push do projeto para o GitHub. O workflow `.github/workflows/build.yml` roda sozinho.
2. Em **Actions → Build mod → Artifacts** baixe `AISuperResolution-1.8.9` (contém `AISuperResolution-1.0.0.jar`).
3. Coloque o `.jar` em `.minecraft/mods` com Forge 1.8.9 (11.15.1.2318) e Java 8.

## Uso
- Tecla **F7**: liga/desliga (configurável em Controles → AI Super Resolution).
- Configurações: **Mods → Minecraft AI Super Resolution → Config** (ou tecla opcional "Abrir configurações").
- Arquivo: `config/aisuperres.cfg`.

## Como funciona (sem ASM/coremod)
1. `RenderTickEvent START`: decide a escala do quadro, (re)aloca o framebuffer só se o tamanho mudou, escolhe o shader.
2. `EntityViewRenderEvent.FogColors` (dentro de `renderWorldPass`, logo antes do `clear`): liga o FBO de baixa resolução e o viewport interno.
3. `RenderWorldLastEvent` (prioridade mais baixa): religa o framebuffer principal, restaura o viewport e desenha a imagem reconstruída (1 passe, 1 quad).
4. Mão, HUD e GUI são desenhados depois, em resolução nativa.
Guardas de segurança (`RenderGameOverlayEvent.Pre`, `DrawScreenEvent.Pre`, `RenderTick END`) impedem que a GUI seja desenhada no alvo de baixa resolução.

## Recursos
- Escalas: 100/85/75/67/60/50/40 %. **100 % = renderização original, custo zero.**
- Bilinear (padrão, 1 amostra) e bicúbico opcional (Catmull-Rom otimizado, 5 amostras).
- Nitidez adaptativa (estilo RCAS) com 4 amostras extras.
- **Ultra Quality Preservation**: nitidez limitada por contraste local (sem halos), limitação da cor final ao intervalo dos 4 texels de origem (sem ringing), compensação parcial de LOD de textura, saída opaca com cores sem alteração.
- Resolução dinâmica: FPS alvo, mín/máx, janela de medição configurável (`adjustIntervalMs`), passos discretos, histerese e back-off após tentativa de subida mal sucedida. O FBO é alocado na escala máxima e a escala muda só via viewport/scissor (sem recriar framebuffer).
- Compatibilidade: detecta OptiFine (reflexão), shaders do OptiFine, renderer substituído, anaglifo, FBO desativado; nesses casos pausa com o motivo exibido. Se outro mod trocar o framebuffer durante o mundo, ou ocorrerem erros de GL, o mod se desativa sozinho (até você mudar uma opção).
- Fallbacks: sem GLSL 2.0 usa bilinear de função fixa (sem nitidez/bicúbico); sem FBO/NPOT o mod fica desativado.
- Overlay opcional (FPS, resolução interna/saída, escala, método, estado da resolução dinâmica).

## Limitações conhecidas
- Bicúbico + nitidez: os vizinhos da nitidez usam bilinear (o centro usa bicúbico) para manter o custo baixo.
- Com VSync, a medição de FPS é limitada pela taxa do monitor; a resolução dinâmica sobe devagar e recua se o FPS cair.
- Linhas finas (contorno de bloco) e aliasing de geometria ficam mais visíveis em escalas baixas.
- A mão do jogador é desenhada em resolução nativa (depois do upscale).
- Mods que desenham sobre o mundo em eventos posteriores ao `RenderWorldLastEvent` podem ver o depth buffer vazio.
- Não testado com OptiFine neste ambiente; com shaders do OptiFine o mod pausa.
