package official.sketchbook.engine.components.interfaces.update;

/** Atualiza dados compartilhados antes do update dos objetos ativos. */
public interface PreUpdatableObject extends ManagedUpdatableObject {
    void preUpdate(float delta);
}
