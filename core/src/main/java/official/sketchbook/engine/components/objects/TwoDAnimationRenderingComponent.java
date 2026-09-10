package official.sketchbook.engine.components.objects;

import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import official.sketchbook.engine.animation_rendering_related.TwoDObjectAnimationPlayer;
import official.sketchbook.engine.animation_rendering_related.Sprite;
import official.sketchbook.engine.animation_rendering_related.SpriteSheetDataHandler;
import official.sketchbook.engine.components.coordinates.Transform;

import java.util.ArrayList;
import java.util.List;

public class TwoDAnimationRenderingComponent {

    /// Lista de camadas de animação
    private final List<AnimationLayer> layers = new ArrayList<>();;

    public boolean isRenderDimensionEqualsToObject = true;

    private boolean disposed = false;

    private SpriteSheetDataHandler currentRenderingSheetHandler;
    private TwoDObjectAnimationPlayer currentRenderingAniPlayer;
    private Transform currentTransform;

    /// Atualiza os componentes responsáveis pela renderização em camadas de imagens e animações
    public void updateVisuals(float delta) {
        //Se a lista estiver vazia não tem porque executarmos o código, early exit.
        if (layers.isEmpty()) return;

        AnimationLayer currentLayer;
        //Percorremos as camadas de animação
        for (int i = 0; i < layers.size(); i++) {
            currentLayer = layers.get(i);

            //Usamos buffers globais para micro-otimização
            currentRenderingSheetHandler = currentLayer.sheetHandler;
            currentRenderingAniPlayer = currentLayer.aniPlayer;
            currentTransform = currentLayer.transform;

            //Atualizamos a posição da sprite usando o componente de transform
            currentRenderingSheetHandler.updatePosition(
                currentTransform.pos.x,
                currentTransform.pos.y
            );

            //Atualizamos a rotação da imagem
            currentRenderingSheetHandler.setRotation(
                currentTransform.rotation.z
            );

            //Determinamos se podemos inverter a imagem em algum eixo
            currentRenderingSheetHandler.mirrorX = currentTransform.mirrorX;
            currentRenderingSheetHandler.mirrorY = currentTransform.mirrorY;

            //Se o tamanho de renderização de um objeto corresponde a seu tamanho lógico
            if (isRenderDimensionEqualsToObject) {
                //Fazemos com que as dimensões de renderização sejam as mesmas da largura e altura passadas
                currentRenderingSheetHandler.renderWidth = currentTransform.dimensions.x;
                currentRenderingSheetHandler.renderHeight = currentTransform.dimensions.y;
            }

            //Se tivermos algum tocador de animações nessa camada atualizamos ele
            if (currentRenderingAniPlayer != null) {
                currentRenderingAniPlayer.update(delta);
            }

        }
    }

    /// Renderiza as camadas
    public void render(SpriteBatch batch) {
        //Early exit caso lista vazia
        if (layers.isEmpty()) return;

        AnimationLayer currentLayer;
        //renderizamos primeiro tudo o que tivermos para renderizar do objeto do jogador
        for (int i = 0; i < layers.size(); i++) {
            currentLayer = layers.get(i);

            currentRenderingSheetHandler = currentLayer.sheetHandler;
            currentRenderingAniPlayer = currentLayer.aniPlayer;

            //Obtemos o nosso handler e chamamos para renderizar
            currentRenderingSheetHandler.renderSprite(
                batch,
                currentRenderingAniPlayer != null ?
                    currentRenderingAniPlayer.getCurrentFrame() :
                    currentLayer.defaultSprite
            );

        }
    }

    /**
     * Adiciona uma nova camada de animação na lista
     *
     * @param spriteDataHandler gerenciador de spritesheets
     * @param aniPlayer tocador de animações
     */
    public void addNewLayer(
        SpriteSheetDataHandler spriteDataHandler,
        TwoDObjectAnimationPlayer aniPlayer,
        Transform transformC
    ) {
        layers.add(
            new AnimationLayer(
                spriteDataHandler,
                aniPlayer,
                transformC
            )
        );
    }


    /**
     * Adiciona uma nova camada de animação na lista
     *
     * @param spriteDataHandler gerenciador de spritesheets
     * @param defaultSprite sprite que iremos usar por não termos um tocador de animações
     */
    public void addNewLayer(
        SpriteSheetDataHandler spriteDataHandler,
        Sprite defaultSprite,
        Transform transformC
    ) {
        layers.add(
            new AnimationLayer(
                spriteDataHandler,
                defaultSprite,
                transformC
            )
        );
    }


    public void dispose() {
        if (disposed) return;

        layers.clear();

        currentRenderingAniPlayer = null;
        currentRenderingSheetHandler = null;
        currentTransform = null;

        disposed = true;
    }

    public List<AnimationLayer> getLayers() {
        return layers;
    }

    public static class AnimationLayer {
        /// Referência a componente que armazena propriedades de dimensões e coordenadas
        public Transform transform;

        /// Gerenciador de dados de sprite sheet
        public SpriteSheetDataHandler sheetHandler;

        /// Gerenciador de animações
        public TwoDObjectAnimationPlayer aniPlayer;

        /// Sprite a ser renderizada caso não passemos um gerenciador de animações
        public official.sketchbook.engine.animation_rendering_related.Sprite defaultSprite;


        AnimationLayer(
            SpriteSheetDataHandler sheetHandler,
            TwoDObjectAnimationPlayer aniPlayer,
            Transform transform
        ) {
            this.sheetHandler = sheetHandler;
            this.aniPlayer = aniPlayer;
            this.transform = transform;
            this.defaultSprite = null;
        }

        public AnimationLayer(
            SpriteSheetDataHandler sheetHandler,
            official.sketchbook.engine.animation_rendering_related.Sprite defaultSprite,
            Transform transform
        ) {
            this.sheetHandler = sheetHandler;
            this.defaultSprite = defaultSprite;
            this.transform = transform;
            this.aniPlayer = null;
        }
    }
}
