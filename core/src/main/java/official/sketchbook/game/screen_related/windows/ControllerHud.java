package official.sketchbook.game.screen_related.windows;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.utils.Align;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.Batch;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.InputListener;
import com.badlogic.gdx.scenes.scene2d.InputEvent;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import com.badlogic.gdx.scenes.scene2d.Touchable;
import com.badlogic.gdx.scenes.scene2d.ui.*;
import com.badlogic.gdx.utils.viewport.ScreenViewport;
import official.sketchbook.Main;
import official.sketchbook.game.components_related.vehicle.pieces.logical.*;
import official.sketchbook.game.components_related.interfaces.interaction.AdjustableConfig;
import official.sketchbook.game.components_related.interfaces.interaction.WiringControllableObjectII;
import official.sketchbook.game.components_related.vehicle.pieces.physical.VehicleDockComponent;
import official.sketchbook.game.components_related.vehicle.pieces.physical.VehicleEngineComponent;
import official.sketchbook.game.gameObject_related.player.Player;
import official.sketchbook.game.screen_related.utils.MenuPanel;

import java.util.ArrayList;
import java.util.Locale;

public final class ControllerHud extends MenuPanel {
    private final Table panel = new Table(), rows = new Table();
    private final ScrollPane scroll = new ScrollPane(rows,new ScrollPane.ScrollPaneStyle());
    private final ArrayList<Runnable> refresh = new ArrayList<>();
    private final ArrayList<ControllerChannel> channels = new ArrayList<>();
    private final ArrayList<Table> groupRows = new ArrayList<>();
    private VehicleControllerComponent controller;
    private Player player;
    private int cursor;
    private float preferredWidth = 510, preferredHeight;
    private float left = Float.NaN, top;
    private final Slider.SliderStyle sliderStyle = new Slider.SliderStyle();

    public ControllerHud(Main app) {
        super(app,new ScreenViewport(),15);
        style.up=skin.newDrawable("pixel",Color.valueOf("384453"));
        style.down=style.checked=skin.newDrawable("pixel",Color.valueOf("19695E"));
        style.over=skin.newDrawable("pixel",Color.valueOf("46617C"));
        sliderStyle.background = skin.newDrawable("pixel",Color.valueOf("384453"));
        sliderStyle.knobBefore = skin.newDrawable("pixel",Color.valueOf("389B95"));
        sliderStyle.background.setMinHeight(5);
        sliderStyle.knobBefore.setMinHeight(5);
        sliderStyle.knob = skin.newDrawable("pixel",Color.valueOf("BDEEEB"));
        sliderStyle.knob.setMinWidth(12);
        sliderStyle.knob.setMinHeight(18);
        panel.setBackground(skin.newDrawable("pixel",Color.valueOf("141A22F5")));
        panel.pad(12);
        rows.top();
        scroll.setFlickScroll(false);
        scroll.setScrollingDisabled(true,false);
        scroll.setFadeScrollBars(false);
        scroll.getStyle().vScrollKnob=skin.newDrawable("pixel",Color.GRAY);
        scroll.getStyle().vScrollKnob.setMinWidth(4);
        scroll.getStyle().vScrollKnob.setMinHeight(20);
        stage.addActor(panel);
    }

    public boolean open() { return controller != null; }

    public void open(Player operator,VehicleControllerComponent device) {
        player=operator;
        controller=device;
        channels.clear();
        for (var group : device.getGroups()) channels.add(new ControllerChannel(group));
        cursor=0;
        player.getControllerC().setInputEnabled(false);
        rebuild();
        show();
        stage.setScrollFocus(scroll);
    }

    public void close() {
        if (!open()) return;
        hide();
        player.getControllerC().setInputEnabled(true);
        controller=null;
        channels.clear();
        player=null;
        rows.clearChildren();
        groupRows.clear();
        refresh.clear();
    }

    private Label label(String title,Color color) {
        var label=new Label(title,new Label.LabelStyle(style.font,color));
        label.setEllipsis(true);
        return label;
    }

    private TextButton pushButton(String text, Runnable action) {
        var button = new TextButton(text,skin);
        button.addListener(new ChangeListener() {
            @Override public void changed(ChangeEvent event, Actor actor) {
                event.cancel();
                action.run();
            }
        });
        return button;
    }

    private void resizePanel() {
        float width = Math.min(preferredWidth,Math.max(1,stage.getWidth()-16));
        float height = preferredHeight > 0 ? preferredHeight : Math.max(150,rows.getPrefHeight()+96);
        panel.setSize(width,Math.min(height,Math.max(1,stage.getHeight()-16)));
        if (Float.isNaN(left)) {
            panel.setPosition(stage.getWidth()/2,stage.getHeight()/2,Align.center);
        } else {
            placePanel(left,top);
        }
    }

    private void placePanel(float x,float y) {
        left = MathUtils.clamp(x,0,Math.max(0,stage.getWidth()-panel.getWidth()));
        top = MathUtils.clamp(y,0,Math.max(0,stage.getHeight()-panel.getHeight()));
        panel.setPosition(Math.round(left),Math.round(stage.getHeight()-top),Align.topLeft);
    }

    private Actor dragHandle() {
        var title = label("::   Terminal  /  "+controller.getId(),Color.SKY);
        title.setTouchable(Touchable.enabled);
        title.addListener(new InputListener() {
            private float dx,dy;
            @Override public boolean touchDown(InputEvent event,float x,float y,int pointer,int button) {
                if (button != Input.Buttons.LEFT) return false;
                dx = event.getStageX()-panel.getX();
                dy = event.getStageY()-panel.getTop();
                return true;
            }

            @Override public void touchDragged(InputEvent event,float x,float y,int pointer) {
                placePanel(event.getStageX()-dx,stage.getHeight()-event.getStageY()+dy);
            }
        });
        return title;
    }

    private Actor resizeHandle() {
        var grip = label("//",Color.SKY);
        grip.setAlignment(Align.center);
        grip.setTouchable(Touchable.enabled);
        grip.addListener(new InputListener() {
            private float x,y,width,height;
            @Override public boolean touchDown(InputEvent event,float localX,float localY,int pointer,int button) {
                if (button != Input.Buttons.LEFT) return false;
                x = event.getStageX();
                y = event.getStageY();
                left = panel.getX();
                top = stage.getHeight()-panel.getTop();
                width = panel.getWidth();
                height = panel.getHeight();
                return true;
            }

            @Override public void touchDragged(InputEvent event,float localX,float localY,int pointer) {
                preferredWidth = Math.max(350,Math.min(stage.getWidth()-16,width+event.getStageX()-x));
                preferredHeight = Math.max(150,Math.min(stage.getHeight()-16,height-event.getStageY()+y));
                resizePanel();
            }
        });
        return grip;
    }

    private TextButton arrow(int direction,Runnable action) {
        var button = pushButton("",action);
        var icon = new Actor() {
            @Override public void draw(Batch batch,float alpha) {
                float old=batch.getPackedColor();
                batch.setColor(Color.WHITE);
                for (int i=0;i<6;i++) batch.draw(skin.get("pixel",Texture.class),
                    getX()+i,getY()+(direction>0?i:5-i),12-2*i,1);
                batch.setPackedColor(old);
            }
        };
        icon.setTouchable(Touchable.disabled);
        button.clearChildren();
        button.add(icon).size(12,6);
        return button;
    }

    private Slider slider(Table controls,int index,float min,float max,java.util.function.Consumer<Float> change) {
        var slider = new Slider(min,max,.01f,false,sliderStyle);
        slider.setDisabled(min == max);
        slider.addListener(new ChangeListener() {
            @Override public void changed(ChangeEvent event,Actor actor) {
                cursor = index;
                change.accept(Math.round(slider.getValue()*100)/100f);
            }
        });
        controls.row();
        controls.add(slider).colspan(4).growX().minWidth(0).height(24).padTop(3);
        return slider;
    }

    private void trackSetting(ControllerChannel channel, WiringControllableObjectII target, Slider slider, Label state) {
        var feedback = target instanceof AdjustableConfig.Feedback source ? source : null;
        refresh.add(new Runnable() {
            private AdjustableConfig previous;
            private int percent = -1;

            @Override public void run() {
                var setting = channel.value(target);
                sync(slider,setting.fraction());
                int actual = feedback == null ? -1 : Math.round(feedback.currentFraction()*100);
                if (setting == previous && actual == percent) return;
                previous = setting;
                percent = actual;
                String current = feedback == null ? "" : feedback.valueLabel() + " " + actual + "% > ";
                state.setText(current + setting.displayValue());
            }
        });
    }

    private static void sync(Slider slider,float value) {
        if (slider.isDragging()) return;
        slider.setProgrammaticChangeEvents(false);
        slider.setValue(value);
        slider.setProgrammaticChangeEvents(true);
    }

    private void rebuild() {
        refresh.clear();
        groupRows.clear();
        rows.clearChildren();
        panel.clearChildren();
        var header=new Table();
        header.add(dragHandle()).growX().height(30).minWidth(0);
        header.add(pushButton("Esc   Close",this::close)).size(106,30);
        panel.add(header).growX().padBottom(8).row();
        boolean anySwitch = false, anyApply = false;
        for (var group : controller.getGroups()) {
            var channel=channels.get(groupRows.size());
            var line=new Table();
            line.setBackground(skin.newDrawable("pixel",Color.valueOf("26303B")));
            line.pad(7);
            var title=label(group.name,Color.WHITE);
            line.add(title).growX().minWidth(0);
            int index=groupRows.size();
            groupRows.add(line);
            refresh.add(() -> title.setColor(cursor==index ? Color.SKY : Color.WHITE));
            if (channel.hasApply()) {
                anyApply = true;
                var apply = pushButton("Apply", () -> {
                    cursor=index;
                    channel.apply();
                });
                line.add(apply).size(88,30).padRight(4);
            }
            if (channel.hasSwitch()) {
                anySwitch = true;
                var lever=createButton("",()->{
                    cursor=index;
                    channel.toggle();
                });
                var knob = new Actor() {
                    @Override public void draw(Batch batch,float alpha) {
                        var pixel=skin.get("pixel",Texture.class);
                        float old=batch.getPackedColor();
                        batch.setColor(.08f,.1f,.14f,1);
                        batch.draw(pixel,getX(),getY(),40,16);
                        batch.setColor(lever.isChecked()?Color.CYAN:Color.LIGHT_GRAY);
                        batch.draw(pixel,getX()+(lever.isChecked()?22:2),getY()+2,16,12);
                        batch.setPackedColor(old);
                    }
                };
                knob.setTouchable(Touchable.disabled);
                lever.getLabelCell().expand(0,0).width(43);
                lever.add(knob).size(40,16);
                lever.setProgrammaticChangeEvents(false);
                line.add(lever).size(112,30);
                refresh.add(() -> {
                    boolean on=channel.engaged();
                    lever.setChecked(on);
                    lever.setText(on ? "ON" : "OFF");
                });
            }
            rows.add(line).growX().minWidth(0).padTop(4).row();
            if (group.isEmpty()) rows.add(label("No linked target",Color.SALMON)).growX().row();
            for (var target : group.getTargets()) {
                var controls=new Table();
                controls.pad(4);
                controls.add(label(target.getId(),Color.LIGHT_GRAY)).growX().minWidth(0);
                var state=label("",Color.WHITE);
                if (target instanceof VehicleEngineComponent motor && group.getConfig(target) instanceof VehicleEngineConfig) {
                    controls.add(state).width(108);
                    var down=arrow(-1,()->{ cursor=index; channel.adjust(motor,-1); });
                    var up=arrow(1,()->{ cursor=index; channel.adjust(motor,1); });
                    controls.add(down).size(40,27).padRight(2);
                    controls.add(up).size(40,27);
                    var power = slider(controls,index,motor.getMinPower(),motor.getMaxPower(),
                        value -> channel.setPower(motor,value));
                    refresh.add(() -> {
                        var config=(VehicleEngineConfig)group.getConfig(motor);
                        sync(power,config.power());
                        state.setText(motor.isBroken() ? "Broken" : String.format(Locale.ROOT,"Power  %.2f",config.power()));
                    });
                } else if (channel.value(target) != null) {
                    controls.add(state).width(146);
                    controls.add(arrow(-1,()->{ cursor=index; channel.adjust(target,-1); })).size(40,27).padRight(2);
                    controls.add(arrow(1,()->{ cursor=index; channel.adjust(target,1); })).size(40,27);
                    var setting = slider(controls,index,0,1,value -> channel.setFraction(target,value));
                    trackSetting(channel,target,setting,state);
                } else if (target instanceof VehicleDockComponent dock) {
                    controls.add(state).width(155);
                    refresh.add(() -> state.setText(!dock.isDockEnabled() ? "Disabled" : dock.isDocked() ? "Docked" : dock.canInteract() ? "Ready to dock" : "No port in range"));
                }
                rows.add(controls).growX().minWidth(0).row();
            }
        }
        if (groupRows.isEmpty()) rows.add(label("No commands configured",Color.LIGHT_GRAY)).growX().row();
        panel.add(scroll).grow().minSize(0).row();
        var footer = new Table();
        footer.add(label("Left / Right   Select     Up / Down   Adjust" + (anyApply ? "     Enter   Apply" : anySwitch ? "     Enter   Switch" : ""), Color.LIGHT_GRAY))
            .growX().minWidth(0);
        footer.add(resizeHandle()).size(26,22);
        panel.add(footer).growX().minWidth(0).padTop(6);
        refresh.forEach(Runnable::run);
        resizePanel();
        scroll.setScrollY(0);
    }

    @Override public void resize(int width,int height) {
        super.resize(width,height);
        if (open()) rebuild();
    }

    @Override public void render(float delta) {
        if (controller.isDisposed() || player.getTriggerC().getNearestInteractable()!=controller) { close(); return; }
        if (!groupRows.isEmpty()) {
            if (Gdx.input.isKeyJustPressed(Input.Keys.RIGHT)) cursor=(cursor+1)%groupRows.size();
            if (Gdx.input.isKeyJustPressed(Input.Keys.LEFT)) cursor=Math.floorMod(cursor-1,groupRows.size());
            var group=controller.getGroups().get(cursor);
            var channel=channels.get(cursor);
            if (Gdx.input.isKeyJustPressed(Input.Keys.ENTER)) {
                if (channel.hasApply()) channel.apply();
                else if (channel.hasSwitch()) channel.toggle();
            }
            int change=Gdx.input.isKeyJustPressed(Input.Keys.UP)?1:Gdx.input.isKeyJustPressed(Input.Keys.DOWN)?-1:0;
            if (change!=0) for (var target:group.getTargets()) {
                if (channel.hasApply()) channel.adjust(target,change);
                else if (target instanceof VehicleEngineComponent motor) channel.adjust(motor,change);
            }
            if (Gdx.input.isKeyJustPressed(Input.Keys.LEFT)||Gdx.input.isKeyJustPressed(Input.Keys.RIGHT)) {
                var line=groupRows.get(cursor);
                scroll.scrollTo(0,line.getY()-36,0,line.getHeight()+36);
            }
        }
        refresh.forEach(Runnable::run);
        stage.act(delta);
        stage.getViewport().apply();
        stage.draw();
    }
}
