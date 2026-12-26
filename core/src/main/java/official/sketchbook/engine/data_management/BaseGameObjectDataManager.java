package official.sketchbook.engine.data_management;

import com.badlogic.gdx.graphics.Camera;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer;
import com.badlogic.gdx.utils.Disposable;
import official.sketchbook.engine.components.coordinates.Transform;
import official.sketchbook.engine.components.interfaces.render.RenderableObjectII;
import official.sketchbook.engine.components.interfaces.update.ManagedUpdatableObject;
import official.sketchbook.engine.components.interfaces.update.PreUpdatableObject;
import official.sketchbook.engine.components.interfaces.update.StaticResourceDisposable;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static official.sketchbook.engine.data_management.RenderableObjectManager.tryAddToRender;
import static official.sketchbook.engine.data_management.RenderableObjectManager.tryRemoveFromRender;

public abstract class BaseGameObjectDataManager {
    /// Lista de objects que precisam de rendering
    protected final RenderableObjectManager renderTree = new RenderableObjectManager();
    private final List<PreUpdatableObject> preUpdateObjects = new ArrayList<>();

    /// Lista de objetos que podem ser iterados
    protected final List<ManagedUpdatableObject>
        updatableObjectToAddList = new ArrayList<>(),        //Lista dos que serão adicionados ainda
        updatableObjectList = new ArrayList<>();             //Lista dos que estão ativos

    /// Rastreamento de todas as classes que passaram pelo manager
    private static final java.util.Map<Class<?>, Integer> resourceOwners = new java.util.HashMap<>();
    protected final Set<Class<? extends Disposable>> registeredClasses = new HashSet<>();

    protected ShapeRenderer shapeRenderer;
    public static List<Transform> toRender = new ArrayList<>();


    /// Flags de identificação de limpeza
    protected boolean
        disposed = false,
        graphicsDisposed = false;

    /// Inicia todos os sistemas nativos dos managers filho
    protected void setupSystems(){
        this.shapeRenderer = new ShapeRenderer();
    }

    /// Atualização dos game objects
    public void update(float delta) {
        this.insertGameObjectsInSys();                          //Tenta adicionar os novos objetos
        for (int i = 0; i < preUpdateObjects.size(); i++) {
            var object = preUpdateObjects.get(i);
            if (!object.isPendingRemoval()) object.preUpdate(delta);
        }
        this.updateGameObjects(delta);                          //Realiza a atualização interna dos objetos
    }

    public void postUpdate() {
        this.postUpdateGameObjects();                           //pós atualização dos objetos
    }

    /// Executa a sequencia de atualização
    protected void updateGameObjects(float delta) {
        ManagedUpdatableObject currentObject;

        //Itera de cima pra baixo
        for (int i = updatableObjectList.size() - 1; i >= 0; i--) {
            //Obtém uma referencia
            currentObject = updatableObjectList.get(i);

            //Se estiver pendente para remoção
            if (currentObject.isPendingRemoval()) {
                removePendingObject(i, currentObject);          //Executa a remoção da pipeline
                continue;                                       //Passa pro próximo objeto
            }

            currentObject.update(delta);                        //Atualização padrão
        }
    }

    /**
     * Executa a remoção do objeto pendente para remoção
     *
     * @param i      Index presente na lista
     * @param object referência do objeto, para impedir ter que obter a referencia diretamente
     */
    protected final void removePendingObject(int i, ManagedUpdatableObject object) {
        unlink(i, object);
        object.destroy();
    }

    private void unlink(int i, ManagedUpdatableObject object) {
        updatableObjectList.remove(i);                       //Remove da lista de objetos ativos
        if (object instanceof PreUpdatableObject) preUpdateObjects.remove(object);

        tryRemoveFromRender(renderTree, object);
    }

    private void link(ManagedUpdatableObject object) {
        updatableObjectList.add(object);
        if (object instanceof PreUpdatableObject pre) preUpdateObjects.add(pre);
        tryAddToRender(renderTree, object);
    }

    public final void transferTo(ManagedUpdatableObject object, BaseGameObjectDataManager destination) {
        if (disposed || destination.disposed || destination == this) throw new IllegalStateException("Invalid transfer");
        int index = updatableObjectList.indexOf(object);
        if (index >= 0) unlink(index, object);
        else if (!updatableObjectToAddList.remove(object)) throw new IllegalStateException("Object not managed");
        destination.register(object);
        destination.link(object);
    }

    /// Tenta inserir os objetos pendentes na lista para atualização antes de começar a atualização geral
    protected void insertGameObjectsInSys() {
        if (updatableObjectToAddList.isEmpty()) return;

        ManagedUpdatableObject currentObject;
        for (int i = 0; i < updatableObjectToAddList.size(); i++) {
            currentObject = updatableObjectToAddList.get(i);

            link(currentObject);
        }
        updatableObjectToAddList.clear();

    }

    /// Atualização tardia dos objetos, geralmente aqueles que precisam ter dados atualizados após o step do mundo
    protected void postUpdateGameObjects() {
        ManagedUpdatableObject currentObject;
        for (int i = 0; i < updatableObjectList.size(); i++) {
            currentObject = updatableObjectList.get(i);

            if (currentObject.isPendingRemoval()) continue;
            currentObject.postUpdate();
        }
    }

    /// Atualiza os visuais dos objetos renderizáveis
    public void updateVisuals(float delta) {
        updateRenderableObjectVisuals(delta);
    }

    /// Percorre o renderManager para atualizar os visuais de cada objeto renderizável
    protected void updateRenderableObjectVisuals(float delta) {
        renderTree.forEachObject(
            obj -> obj.updateVisuals(delta)
        );
    }

    /// Executa a renderização dos objetos
    public void render(SpriteBatch batch) {
        drawRenderableObjects(batch);
    }

    /// Percorre o renderManager e renderiza todos os objetos que podem ser renderizados
    protected void drawRenderableObjects(SpriteBatch batch) {
        renderTree.forEachObject(
            obj -> obj.render(batch)
        );
    }

    /// Executa a sequencia de destruição do manager
    public final void destroyManager() {
        if (disposed) return;
        this.onManagerDestruction();

        this.dispose();
        this.disposeGraphics();
    }

    /// Sequencia de destruição customizável por instancia
    protected abstract void onManagerDestruction();

    public void renderNotPhysicalObjects(Camera gameCamera) {
        if (shapeRenderer == null) return;

        shapeRenderer.setProjectionMatrix(gameCamera.combined);
        shapeRenderer.begin(ShapeRenderer.ShapeType.Line);
        shapeRenderer.setColor(0, 0.5f, 1, 0.7f);  // Azul piscina

        // Itera pelos líquidos da sala
        for (int i = 0; i < toRender.size(); i++) {
            Transform t = toRender.get(i);

            shapeRenderer.rect(
                t.pos.x, t.pos.y, t.dimensions.x, t.dimensions.y);
        }

        shapeRenderer.end();

        toRender.clear();
    }

    /// Dispose completo do manager
    public final void dispose() {
        if (disposed) return;

        //Dispose dos dados de cada instancia do manager, para evitar ter que manipular o dispose o tempo
        disposeGeneralData();
        //Dispose dos gameObjects
        disposeGameObjectInstances();
        //Dispose dos dados estáticos de todos os gameObjects que percorreram o manager
        disposeGameObjectsStaticResourcesOnce();
        //Dispose das listas usadas
        disposeLists();
        //Dispose de dados finais
        disposeCriticalData();

        disposed = true;
    }

    /// Limpa os dados gerais que podem ser limpos no começo da limpeza
    protected abstract void disposeGeneralData();

    /// Limpa os dados críticos que podem ser limpos apenas no final de tudo
    protected abstract void disposeCriticalData();

    /// Realiza um dispose dos dados pro instancia dos GameObjects existentes dentro do manager
    protected void disposeGameObjectInstances() {
        // Um reset pode ocorrer antes do primeiro update da tela.
        for (int i = 0; i < updatableObjectToAddList.size(); i++) {
            updatableObjectToAddList.get(i).dispose();
        }
        for (int i = 0; i < updatableObjectList.size(); i++) {
            updatableObjectList.get(i).dispose();
        }
    }

    /// Limpa as listas existentes
    protected void disposeLists() {
        updatableObjectList.clear();
        preUpdateObjects.clear();
        updatableObjectToAddList.clear();
        registeredClasses.clear();
    }

    /// Dispose dos gráficos
    public final void disposeGraphics() {
        if (graphicsDisposed) return;
        //Realiza uma limpeza de dados gráficos gerais,
        // como as textures dos objetos renderizaveis e outros que precisam ser feitos em thread-safe
        disposeGeneralGraphics();
        //Dispose crítico que precisa ser feito por último
        disposeCriticalGraphics();

        graphicsDisposed = true;
    }

    /// Dispose geral dos gráficos
    protected void disposeGeneralGraphics() {
        renderTree.dispose();
        if (shapeRenderer != null) shapeRenderer.dispose();
    }

    protected void disposeCriticalGraphics() {
        toRender.clear();
    }

    /**
     * Limpa recursos estáticos de forma SEGURA.
     * <p>
     * Itera por TODAS as classes registradas (em registeredClasses),
     * não apenas as que ainda estão ativas.
     * Isso garante que mesmo classes cujos objetos foram removidos
     * tenham seus recursos estáticos limpos.
     */
    protected final void disposeGameObjectsStaticResourcesOnce() {
        Set<Class<? extends Disposable>> cleanedClasses = new HashSet<>();

        // Usa registeredClasses (todas as classes que PASSARAM pelo manager)
        // Em vez de apenas as ativas
        for (Class<? extends Disposable> clazz : registeredClasses) {

            // Pula se já foi disposado
            if (cleanedClasses.contains(clazz)) {
                continue;
            }

            // Só tenta reflection se implementar interface
            if (!StaticResourceDisposable.class.isAssignableFrom(clazz)) {
                continue;
            }

            if (resourceOwners.merge(clazz, -1, Integer::sum) > 0) continue;
            resourceOwners.remove(clazz);
            try {
                Method method = clazz.getMethod("disposeStaticResources");
                method.invoke(null);
                cleanedClasses.add(clazz);
            } catch (NoSuchMethodException e) {
                System.err.println("ERRO: Classe " + clazz.getSimpleName() +
                    " implementa StaticResourceDisposable mas não tem disposeStaticResources()");
            } catch (Exception e) {
                System.err.println("Erro ao disposar recursos estáticos de " + clazz.getSimpleName());
            }
        }
    }

    /// Adiciona um gameObject para ser gerenciado
    public void addObject(ManagedUpdatableObject go) {
        //Prepara para inserir na pipeline
        updatableObjectToAddList.add(go);
        register(go);
    }

    private void register(ManagedUpdatableObject go) {
        //Registra a classe para permitir a limpeza de dados estaticos futuramente
        if (registeredClasses.add(go.getClass()) && go instanceof StaticResourceDisposable)
            resourceOwners.merge(go.getClass(), 1, Integer::sum);
    }

    /// Usa a pipeline interna para marcar um objeto para ser destruido internamente
    public void removeObject(ManagedUpdatableObject go) {
        if (updatableObjectList.contains(go)) {
            go.markToDestroy();
        }
    }

    public List<ManagedUpdatableObject> getObjectList() {
        return updatableObjectList;
    }

    public RenderableObjectManager getRenderTree() {
        return renderTree;
    }
}
