package official.sketchbook.engine.data_management;

import official.sketchbook.engine.components.coordinates.Transform;
import official.sketchbook.engine.components.interfaces.render.CompositeRenderableObjectII;
import official.sketchbook.engine.components.interfaces.render.OptmizedRenderableObjectII;
import official.sketchbook.engine.components.interfaces.render.RenderableObjectII;

import java.util.IdentityHashMap;
import java.util.List;
import java.util.function.Consumer;

/**
 * Gerenciador de renderização otimizado usando busca binária ordenada por renderIndex.
 * Mantém objetos automaticamente ordenados por renderIndex sem necessidade de sort.
 * <p>
 * Inserção/Remoção: O(log n)
 * Iteração: O(n)
 * Mudança de índice: O(log n) + O(log n)
 */
public class RenderableObjectManager {

    private ObjectBucket[] buckets;
    private int[] bucketKeys;
    private int bucketCount = 0;

    private final CullBounds cachedBounds;

    /// Buffers reutilizáveis de AABB rotacionado, indexados por objeto.
    /// Evita alocar um BoundsCache novo a cada frame para cada objeto otimizado.
    private final IdentityHashMap<OptmizedRenderableObjectII, BoundsCache> boundsBuffers;

    private boolean disposed = false;

    public RenderableObjectManager() {
        this.cachedBounds = new CullBounds();
        this.boundsBuffers = new IdentityHashMap<>();

        this.buckets = new ObjectBucket[ObjectBucket.INITIAL_CAPACITY];
        this.bucketKeys = new int[ObjectBucket.INITIAL_CAPACITY];
    }

    private ObjectBucket getOrCreateBucket(int renderIndex) {
        /// Busca binária pelo renderIndex
        int lo = 0, hi = bucketCount - 1;
        while (lo <= hi) {
            int mid = (lo + hi) >>> 1;
            if (bucketKeys[mid] == renderIndex) return buckets[mid];
            if (bucketKeys[mid] < renderIndex) lo = mid + 1;
            else hi = mid - 1;
        }

        /// Não encontrado -> insere na posição correta
        if (bucketCount == buckets.length) {
            buckets = java.util.Arrays.copyOf(buckets, bucketCount * 2);
            bucketKeys = java.util.Arrays.copyOf(bucketKeys, bucketCount * 2);
        }

        /// Abre espaço e insere ordenado
        System.arraycopy(buckets, lo, buckets, lo + 1, bucketCount - lo);
        System.arraycopy(bucketKeys, lo, bucketKeys, lo + 1, bucketCount - lo);

        buckets[lo] = new ObjectBucket();
        bucketKeys[lo] = renderIndex;
        bucketCount++;

        return buckets[lo];
    }

    /// Adicionamos um objeto à pipeline
    public void add(RenderableObjectII obj) {
        //Buscamos um bucket ou criamos um
        getOrCreateBucket(      //Passamos o index de renderização
            obj.getRenderIndex()
        ).add(                  //Passamos depois de achar
            obj
        );

        //Objetos otimizados ganham buffer de AABB rotacionado próprio no manager
        if (obj instanceof OptmizedRenderableObjectII) {
            boundsBuffers.put((OptmizedRenderableObjectII) obj, new BoundsCache());
        }
    }

    /// Removemos um objeto da tree
    public void remove(RenderableObjectII obj) {
        int idx = findBucketIndex(obj.getRenderIndex());
        if (idx < 0) return;
        buckets[idx].remove(obj);
        if (buckets[idx].isEmpty()) removeBucketAt(idx);

        if (obj instanceof CompositeRenderableObjectII composite) {
            for (var child : composite.getRenderableObjList()) boundsBuffers.remove(child);
        }
        if (obj instanceof OptmizedRenderableObjectII) {
            boundsBuffers.remove(obj);
        }
    }

    private int findBucketIndex(int renderIndex) {
        int lo = 0, hi = bucketCount - 1;
        while (lo <= hi) {
            int mid = (lo + hi) >>> 1;
            if (bucketKeys[mid] == renderIndex) return mid;
            if (bucketKeys[mid] < renderIndex) lo = mid + 1;
            else hi = mid - 1;
        }
        return -1;
    }

    private void removeBucketAt(int idx) {
        System.arraycopy(buckets, idx + 1, buckets, idx, bucketCount - idx - 1);
        System.arraycopy(bucketKeys, idx + 1, bucketKeys, idx, bucketCount - idx - 1);
        buckets[--bucketCount] = null;
    }

    /// Executa a atualização da mudança de index de renderização de um objeto,
    ///  não basta só mudar no objeto precisamos também aplicar aqui dentro,
    ///  fazemos isso para justamente controlar a quantidade de vezes que mudamos a tree
    public void updateRenderIndex(RenderableObjectII obj, int oldIndex) {
        int newIndex = obj.getRenderIndex();
        if (oldIndex == newIndex) return;
        int idx = findBucketIndex(oldIndex);
        if (idx >= 0) {
            buckets[idx].remove(obj);
            if (buckets[idx].isEmpty()) removeBucketAt(idx);
        }
        getOrCreateBucket(newIndex).add(obj);
    }

    /// Executa um código para cada objeto renderizável,
    ///  deve ser usado para chamar o render e atualização de visuais
    public void forEachObject(Consumer<RenderableObjectII> action) {
        for (int i = 0; i < bucketCount; i++) {
            buckets[i].forEach(action);
        }
    }

    /// Executa um código para cada objeto renderizável,
    ///  desde que este esteja dentro dos limites passados e cacheados,
    ///  deve ser usado para chamar o render e atualização de visuais
    public void forEachObject(
        Consumer<RenderableObjectII> action,
        float camX, float camY,
        float viewWidth, float viewHeight
    ) {
        cachedBounds.minX = camX - viewWidth * 0.5f;
        cachedBounds.maxX = camX + viewWidth * 0.5f;
        cachedBounds.minY = camY - viewHeight * 0.5f;
        cachedBounds.maxY = camY + viewHeight * 0.5f;

        for (int i = 0; i < bucketCount; i++) {
            buckets[i].forEachCulled(action, cachedBounds);
        }
    }

    /// Atualiza as dimensões em buffer
    private void updateCullBounds(float camX, float camY, float viewWidth, float viewHeight) {
        cachedBounds.minX = camX - viewWidth / 2f;
        cachedBounds.maxX = camX + viewWidth / 2f;
        cachedBounds.minY = camY - viewHeight / 2f;
        cachedBounds.maxY = camY + viewHeight / 2f;
    }

    /// Recalcula o AABB rotacionado de um objeto e guarda no buffer reutilizável do manager.
    ///  Sempre recalcula (sem dirty flag) - o buffer existe só para evitar alocação por frame.
    private BoundsCache updateBounds(OptmizedRenderableObjectII obj) {
        BoundsCache cache = boundsBuffers.get(obj);
        if (cache == null) {
            cache = new BoundsCache();
            boundsBuffers.put(obj, cache);
        }

        Transform t = obj.getTransform();
        if (t == null) {
            cache.valid = false;
            return cache;
        }

        float halfW = t.dimensions.x * 0.5f;
        float halfH = t.dimensions.y * 0.5f;
        float rotZ = t.rotation.z;

        if (rotZ == 0f) {
            cache.rotatedHalfWidth = halfW;
            cache.rotatedHalfHeight = halfH;
        } else {
            float rad = (float) Math.toRadians(rotZ);
            float cos = Math.abs((float) Math.cos(rad));
            float sin = Math.abs((float) Math.sin(rad));
            cache.rotatedHalfWidth = halfW * cos + halfH * sin;
            cache.rotatedHalfHeight = halfW * sin + halfH * cos;
        }

        cache.centerX = t.pos.x + halfW;
        cache.centerY = t.pos.y + halfH;
        cache.valid = true;

        return cache;
    }

    /// Limpa as referencias armazenadas dentro do sistema
    public void clear() {
        for (int i = 0; i < bucketCount; i++) {
            buckets[i].clear();
            buckets[i] = null;
        }
        bucketCount = 0;
        boundsBuffers.clear();
    }

    /// Buffer de bounds de tela
    private static class CullBounds {
        float minX, maxX, minY, maxY;
    }

    /// Buffer reutilizável de AABB rotacionado por objeto.
    ///  Não é cache com invalidação: é recalculado a cada consulta, apenas evita realocação.
    private static class BoundsCache {
        float centerX, centerY, rotatedHalfWidth, rotatedHalfHeight;
        boolean valid;
    }

    /// Realiza um dispose dos dados gráficos gerais
    public void dispose() {
        if (disposed) return;
        //Realiza a limpeza dos gráficos
        forEachObject(RenderableObjectII::disposeGraphics);
        //Limpa a lista existente
        clear();
        disposed = true;
    }

    public static void tryRemoveFromRender(
        RenderableObjectManager manager,
        Object toAdd
    ) {
        if (toAdd instanceof RenderableObjectII) {
            manager.remove(
                (RenderableObjectII) toAdd
            );
        }
    }

    public static void tryAddToRender(
        RenderableObjectManager manager,
        Object toAdd
    ) {
        if (toAdd instanceof RenderableObjectII) {
            manager.add(
                (RenderableObjectII) toAdd
            );
        }

    }

    /// Classe interna que gerencia um array de objetos com tamanho dinâmico.
    ///  Não-estática: precisa acessar updateBounds(...) do manager externo.
    private class ObjectBucket {
        private RenderableObjectII[] items;
        private int size = 0;

        public static final int
            INITIAL_CAPACITY = 8,
            DEFAULT_BUCKET_SIZE = 32;

        ObjectBucket() {
            this.items = new RenderableObjectII[DEFAULT_BUCKET_SIZE];
        }

        /// Adiciona mais objetos no balde
        void add(RenderableObjectII obj) {
            if (size == items.length) {
                // Expande o array quando necessário
                RenderableObjectII[] newItems = new RenderableObjectII[items.length * 2];
                System.arraycopy(items, 0, newItems, 0, items.length);
                this.items = newItems;
            }
            items[size++] = obj;
        }

        /// Remove um objeto do balde
        void remove(RenderableObjectII obj) {
            for (int i = 0; i < size; i++) {
                if (items[i] == obj) {
                    // Move o último elemento para a posição do removido
                    items[i] = items[--size];
                    items[size] = null; // Limpa referência para GC
                    return;
                }
            }
        }

        /// Código a ser executado para todos os objetos dentro de nossa array
        void forEach(Consumer<RenderableObjectII> action) {

            for (int i = 0; i < size; i++) {

                RenderableObjectII obj = items[i];

                if (!obj.canRender())
                    continue;

                if (obj instanceof OptmizedRenderableObjectII) {

                    if (!((OptmizedRenderableObjectII) obj).isInScreen())
                        continue;
                }

                action.accept(obj);
            }
        }

        /// Código a ser executado para todos os objetos dentro de nossa array,
        ///  desde que estejam dentro dos limites de tela,
        ///  com uma pequena margem de folga
        void forEachCulled(
            Consumer<RenderableObjectII> action,
            CullBounds bounds
        ) {

            for (int i = 0; i < size; i++) {

                RenderableObjectII obj = items[i];

                if (!(obj instanceof OptmizedRenderableObjectII)) {
                    // O composto pode não ter Transform próprio. Seus filhos ainda precisam da visibilidade.
                    if (obj instanceof CompositeRenderableObjectII composite) isInBounds(composite,bounds);
                    if (obj.canRender())
                        action.accept(obj);

                    continue;
                }

                OptmizedRenderableObjectII optimized =
                    (OptmizedRenderableObjectII) obj;

                boolean inScreen;

                if (optimized instanceof CompositeRenderableObjectII) {

                    inScreen = isInBounds(
                        (CompositeRenderableObjectII) optimized,
                        bounds
                    );

                } else {

                    inScreen = isInBounds(
                        optimized,
                        bounds
                    );
                }

                optimized.setInScreen(inScreen);

                if (inScreen && obj.canRender()) {
                    action.accept(obj);
                }
            }
        }

        /// Verifica se o objeto que pode ser renderizado está com todas suas seções dentro da tela
        private boolean isInBounds(
            CompositeRenderableObjectII object,
            CullBounds bounds
        ) {

            List<? extends RenderableObjectII> list =
                object.getRenderableObjList();

            if (list == null || list.isEmpty())
                return true;

            boolean anyVisible = false;

            for (int i = 0; i < list.size(); i++) {

                RenderableObjectII renderable =
                    list.get(i);

                if (!(renderable instanceof OptmizedRenderableObjectII))
                    continue;

                OptmizedRenderableObjectII optimized =
                    (OptmizedRenderableObjectII) renderable;

                boolean visible =
                    isInBounds(
                        optimized,
                        bounds
                    );

                optimized.setInScreen(visible);

                if (visible)
                    anyVisible = true;
            }

            return anyVisible;
        }

        /// Verificamos se o objeto está dentro dos limites da tela,
        ///  usando o buffer de AABB rotacionado do manager (sem dirty flag, recalcula sempre)
        private boolean isInBounds(
            OptmizedRenderableObjectII obj,
            CullBounds bounds
        ) {

            BoundsCache cache = updateBounds(obj);

            if (!cache.valid)
                return true;

            return !(
                cache.centerX + cache.rotatedHalfWidth < bounds.minX ||
                    cache.centerX - cache.rotatedHalfWidth > bounds.maxX ||
                    cache.centerY + cache.rotatedHalfHeight < bounds.minY ||
                    cache.centerY - cache.rotatedHalfHeight > bounds.maxY
            );
        }

        /// Limpa a bucket
        void clear() {
            // Limpa as referencias para permitir GC
            for (int i = 0; i < size; i++) {
                items[i] = null;
            }
            size = 0;
        }

        int size() {
            return size;
        }

        boolean isEmpty() {
            return size == 0;
        }
    }
}
