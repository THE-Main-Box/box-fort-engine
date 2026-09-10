package official.sketchbook.engine.obj_tree.projectile_related.models;

import official.sketchbook.engine.components.coordinates.Transform;
import official.sketchbook.engine.components.interfaces.integration_interfaces.object_tree.physics.MovableObjectII;
import official.sketchbook.engine.components.movement.MovementComponent;
import official.sketchbook.engine.components.projectile.ProjectileControllerComponent;
import official.sketchbook.engine.components.sys_utils.management.ComponentManager;
import official.sketchbook.engine.util.pools.CustomPool;
import official.sketchbook.game.util.pools.ProjectilePool;

public abstract class BaseProjectile
    implements
    CustomPool.Poolable,
    MovableObjectII,
    com.badlogic.gdx.utils.Disposable {

    protected ProjectilePool<?> ownerPool;

    /// Componente de transformação, me permite iterar por dimensões e por unidades de coordenadas
    protected Transform transform;
    /// Componente de movimentação, me permite lidar com movimentos e outras coisas
    protected MovementComponent moveC;
    /// Componente de controle do projétil
    protected ProjectileControllerComponent controllerC;
    /// Lista de componentes que precisam ser atualizados e disposed
    protected ComponentManager componentManager;

    /// Flags de estado relacionado a pool
    protected boolean
        reset,
        disposed;

    public BaseProjectile(
        ProjectilePool<?> ownerPool
    ) {
        //Colocamos como reset pois ainda não iniciamos nada
        this.reset = true;

        this.transform = new Transform();
        this.componentManager = new ComponentManager();

        this.ownerPool = ownerPool;

    }

    /// Inicia os componentes para prepararmos para o uso da pool
    protected abstract void initComponents();

    /// Inicia o controlador do projétil
    protected abstract void initController();

    /// Inicia o projétil e o torna ativo para ser usado
    public final void activate(
        float x,
        float y,
        float rotation
    ) {
        if (ownerPool == null || disposed) return;

        //Marca o projétil como não sendo resetado, pois estamos iniciando o projétil aqui
        this.reset = false;

        //Fazemos o projétil entrar na pipeline de objetos ativos
        this.ownerPool.addToActive(this);

        //Executa a inicialização de cada instância
        executeProjectileActivation(
            x,
            y,
            rotation
        );

        controllerC.start();
    }

    /// Sequencia de ativação do projétil, de cada instancia
    protected void executeProjectileActivation(
        float x,
        float y,
        float rotation
    ) {
        this.transform.pos.x = x;
        this.transform.pos.y = y;
        this.transform.rotation.z = rotation;
    }

    /// Chama os métodos de disparo do controlador
    public void launch() {
        controllerC.launch();
    }

    public final void update(float delta) {
        //Se o projétil estiver resetado ou disposed, não atualizamos
        if (reset || disposed) return;
        updateComponents(delta);
        executeUpdate(delta);
    }

    public final void postUpdate() {
        //Se o projétil estiver resetado ou disposed não atualizamos
        if (reset || disposed) return;
        postUpdateComponents();
        executePostUpdate();
    }

    /// Execução de atualização dentro de cada instancia
    protected abstract void executeUpdate(float delta);

    /// Execução de pós atualização dentro de cada instancia
    protected abstract void executePostUpdate();

    /// Atualiza todos os componentes
    private void updateComponents(float delta) {
        componentManager.update(delta);
    }

    /// Realiza a pós atualização de todos os componentes
    private void postUpdateComponents() {
        componentManager.postUpdate();
    }

    public abstract void onCollisionDetection();

    public abstract void onEndCollisionDetection();

    /// Sequencia de destruição de um projétil
    @Override
    public final void destroy() {
        executeProjectileDestruction();

        this.reset();
        this.dispose();
    }

    /// Sequencia de destruição antes do reset e dispose dos dados
    protected abstract void executeProjectileDestruction();

    @Override
    public final void reset() {
        //Se já tivermos realizado um reset não resetamos novamente
        //Também evitamos de prosseguir caso já tenhamos realizado um dispose dos dados
        if (reset || disposed) return;
        controllerC.reset();
        executeReset();
        reset = true;
    }

    /// Execução de reset dentro de cada instancia
    protected abstract void executeReset();

    public final void dispose() {
        //Se já tivermos realizado um disposed ou ainda não tivermos resetado os dados não podemos realizar o dispose
        if (disposed || !reset) return;

        disposeGeneralData();
        disposeComponents();
        nullifyReferences();
        disposeCriticalData();

        disposed = true;
    }


    /// realiza o dispose de dados inicial
    protected abstract void disposeGeneralData();

    /// Limpa os componentes
    protected void disposeComponents() {
        componentManager.dispose();
    }

    /// Limpa as referenciais
    protected void nullifyReferences() {
        moveC = null;
        transform = null;
        componentManager = null;
        ownerPool = null;
        controllerC = null;
    }

    public boolean isDisposed() {
        return disposed;
    }

    public void setDisposed(boolean disposed) {
        this.disposed = disposed;
    }

    /// Realiza o dispose final de dados, geralmente aqueles que precisam ser limpos por último
    protected abstract void disposeCriticalData();

    public MovementComponent getMoveC() {
        return moveC;
    }

    public Transform getTransform() {
        return transform;
    }

    public ProjectileControllerComponent getControllerC() {
        return controllerC;
    }

    public ProjectilePool<?> getOwnerPool() {
        return ownerPool;
    }

    @Override
    public boolean isReset() {
        return reset;
    }
}
