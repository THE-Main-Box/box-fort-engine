package official.sketchbook.game.components_related.vehicle.base;


import official.sketchbook.engine.dataSavingSys.SaveMapper;
import official.sketchbook.engine.dataSavingSys.SaveField;
import official.sketchbook.engine.components.interfaces.util.Component;
import official.sketchbook.game.gameObject_related.vehicle.VehicleSection;
import official.sketchbook.game.util.enumerators.VehicleComponentType;
import official.sketchbook.engine.util.serialization.instantiation.EmbeddedSaveData;
import official.sketchbook.engine.util.serialization.instantiation.SaveData;

import java.util.Map;

public abstract class VehicleBaseComponent implements Component, EmbeddedSaveData {

    /// Identificação
    @SaveField(identifier = true) protected String id;             //Id importante para decifrar quem é

    ///Tipo de componente
    protected VehicleComponentType type;

    /// Seção que iremos anexar o objeto
    protected VehicleSection ownerSection;

    private boolean disposed = false;

    public VehicleBaseComponent() {
    }

    public VehicleBaseComponent(String id, VehicleComponentType type) {
        this.id = id;
        this.type = type;
    }

    @Override
    public SaveData toSaveData() {
        return SaveMapper.write(this).putTypeKey(SaveMapper.key(getClass()));
    }

    @Override
    public void load(SaveData data) {
        SaveMapper.read(this, data);
    }

    public void attachToSection(VehicleSection section) {
        this.ownerSection = section;
    }

    @Override
    public final void update(float delta) {
        executeUpdate(delta);
    }

    protected void executeUpdate(float delta){}

    @Override
    public final void postUpdate() {
        executePostUpdate();
    }

    protected void executePostUpdate(){}

    @Override
    public void initObject() {

    }

    public void resolveReferences(Map<String, VehicleBaseComponent> byId){}

    @Override
    public void executeDispose() {

    }

    @Override
    public void nullifyReferences() {
        this.id = null;
        this.type = null;
        this.ownerSection = null;
    }

    @Override
    public boolean isDisposed() {
        return disposed;
    }

    @Override
    public void setDisposed(boolean disposed) {
        this.disposed = disposed;
    }

    public boolean canUse() {
        return true;
    }

    public boolean toUpdate(){
        return false;
    }
    public boolean toPostUpdate(){
        return false;
    }
    public boolean toRender(){
        return false;
    }

    public String getId() {
        return id;
    }

    public VehicleComponentType getType() {
        return type;
    }

}
