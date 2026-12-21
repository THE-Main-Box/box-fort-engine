package official.sketchbook.game.components_related.vehicle.pieces.logical;

import com.badlogic.gdx.math.MathUtils;
import official.sketchbook.engine.components.sys_utils.system_utilitary.ControllerGroup;
import official.sketchbook.game.components_related.interfaces.interaction.AdjustableConfig;
import official.sketchbook.game.components_related.interfaces.interaction.WirableConfigurable;
import official.sketchbook.game.components_related.interfaces.interaction.WiringControllableObjectII;
import java.util.IdentityHashMap;
import official.sketchbook.game.components_related.vehicle.pieces.physical.VehicleDockComponent;
import official.sketchbook.game.components_related.vehicle.pieces.physical.VehicleDockComponent.DockConfig;
import official.sketchbook.game.components_related.vehicle.pieces.physical.VehicleEngineComponent;

/** A alavanca e os valores preparados para aplicação são independentes. */
public final class ControllerChannel {
    private final ControllerGroup group;
    private final IdentityHashMap<WiringControllableObjectII, AdjustableConfig> pending = new IdentityHashMap<>();

    public ControllerChannel(ControllerGroup group) { this.group = group; }

    public boolean hasSwitch() {
        for (var target : group.getTargets())
            if (target instanceof VehicleEngineComponent || target instanceof VehicleDockComponent) return true;
        return false;
    }

    public boolean engaged() {
        if (!hasSwitch()) return false;
        for (var target : group.getTargets()) {
            var config = group.getConfig(target);
            if (target instanceof VehicleEngineComponent motor && config instanceof VehicleEngineConfig command) {
                if (motor.isBroken()) return false;
                boolean active = !Boolean.FALSE.equals(command.active());
                if (motor.isActive() != active) return false;
                float power = MathUtils.clamp(command.power(), motor.getMinPower(),motor.getMaxPower());
                if (active && !MathUtils.isEqual(motor.getTargetPower(), power)) return false;
            } else if (target instanceof VehicleDockComponent dock && config instanceof DockConfig command) {
                if (command.docked() == null ? dock.isDockEnabled() != command.enabled() : dock.isDocked() != command.docked())
                    return false;
            }
        }
        return true;
    }

    public void toggle() {
        boolean enable = !engaged();
        for (var target : group.getTargets()) {
            var config = group.getConfig(target);
            if (target instanceof VehicleEngineComponent motor && config instanceof VehicleEngineConfig command) {
                if (!motor.canInteractByWire()) continue;
                motor.setCurrentConfiguration(enable ? command : new VehicleEngineConfig(command.power(), !motor.isActive()));
                motor.interactByWiring();
            } else if (target instanceof VehicleDockComponent dock && config instanceof DockConfig command) {
                if (enable) {
                    dock.setCurrentConfiguration(command);
                    dock.interactByWiring();
                } else if (command.docked() == null) dock.setDockEnabled(!command.enabled());
                else dock.requestCoupling(!command.docked());
            }
        }
    }

    public boolean hasApply() {
        for (var target : group.getTargets())
            if (group.getConfig(target) instanceof AdjustableConfig) return true;
        return false;
    }

    public AdjustableConfig value(WiringControllableObjectII target) {
        if (pending.containsKey(target)) return pending.get(target);
        return group.getConfig(target) instanceof AdjustableConfig config ? config : null;
    }

    public void adjust(WiringControllableObjectII target, int direction) {
        var config = value(target);
        if (config != null) pending.put(target, config.adjusted(direction));
    }

    public void setFraction(WiringControllableObjectII target,float fraction) {
        var config = value(target);
        if (config != null) pending.put(target,config.atFraction(MathUtils.clamp(fraction,0,1)));
    }

    public void apply() {
        for (var target : group.getTargets()) {
            var config = value(target);
            if (config == null || !(target instanceof WirableConfigurable device) || !target.canInteractByWire()) continue;
            group.setConfig(target,config);
            device.setCurrentConfiguration(config);
            target.interactByWiring();
            pending.remove(target);
        }
    }

    public void adjust(VehicleEngineComponent motor,int direction) {
        if (!(group.getConfig(motor) instanceof VehicleEngineConfig command)) return;
        setPower(motor,Math.round(command.power()*100 + direction*10)/100f);
    }

    public void setPower(VehicleEngineComponent motor,float power) {
        if (!(group.getConfig(motor) instanceof VehicleEngineConfig command)) return;
        float next = MathUtils.clamp(power,motor.getMinPower(),motor.getMaxPower());
        boolean running = engaged() && motor.isActive();
        group.setConfig(motor,new VehicleEngineConfig(next,command.active()));
        if (running) motor.setPower(next);
    }
}
