package official.sketchbook.engine.obj_tree;

import official.sketchbook.engine.components.interfaces.update.ManagedUpdatableObject;
import official.sketchbook.engine.components.sys_utils.management.ComponentManager;
import official.sketchbook.engine.data_management.BaseGameObjectDataManager;

public abstract class GameObject implements ManagedUpdatableObject {
    ///Flags de gerenciamênto
    protected boolean
        disposed = false,       //Se fomos limpos
        pendingRemoval = false; //Se vamos ser removidos

    ///Gerenciador de componentes
    protected ComponentManager componentManager;

    ///Gerenciador de objetos
    protected final BaseGameObjectDataManager objectManager;

    public GameObject(BaseGameObjectDataManager objectManager) {
        this.objectManager = objectManager;
        this.objectManager.addObject(this);

        this.componentManager = new ComponentManager();
    }

    //~//~//~//~//update//~//~//~//~//
    @Override
    public final void update(float delta){
        updateComponents(delta);
        executeUpdate(delta);
    }

    ///Atualiza os componentes existentes
    protected void updateComponents(float delta){
        componentManager.update(delta);
    }

    ///Executa a atualização
    protected abstract void executeUpdate(float delta);

    //~//~//~//~//PostUpdate//~//~//~//~//
    @Override
    public final void postUpdate(){
        postUpdateComponents();
        executePostUpdate();
    }

    /// Pós-atualiza os componentes existentes
    protected void postUpdateComponents(){
        componentManager.postUpdate();
    }

    ///Executa a pós-atualização
    protected abstract void executePostUpdate();


    //~//~//~//~//dispose-destroy//~//~//~//~//

    /// Sequência de destruição de objeto
    public final void destroy() {
        if (disposed) return;           //se já limpamos não podemos prosseguir nessa sequencia de eventos
        this.onObjectDestruction();     //Código personalizado antes de eliminarmos o objeto
        this.dispose();                 //Realiza a limpeza dos dados
    }

    /// Callback para lógica customizada de destruição
    protected abstract void onObjectDestruction();

    public void markToDestroy() {
        this.pendingRemoval = true;
    }

    public boolean isPendingRemoval() {
        return pendingRemoval;
    }

    @Override
    public void executeDispose() {
        componentManager.dispose();
    }

    @Override
    public void nullifyReferences() {
        componentManager = null;
    }

    @Override
    public boolean isDisposed() {
        return disposed;
    }

    @Override
    public void setDisposed(boolean disposed) {
        this.disposed = disposed;
    }
}
