package official.sketchbook.engine.components.interfaces.integration_interfaces.object_tree.physics;


import official.sketchbook.engine.data_management.PhysicalGameObjectDataManager;

public interface PhysicalGameObjectII extends PhysicalObjectII {
    PhysicalGameObjectDataManager getPhysicalManager();


}
