package official.sketchbook.engine.editor;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.scenes.scene2d.*;
import com.badlogic.gdx.scenes.scene2d.ui.*;
import com.badlogic.gdx.scenes.scene2d.utils.ClickListener;
import com.badlogic.gdx.utils.JsonValue;

import java.nio.file.Files;
import java.nio.file.StandardOpenOption;
import com.badlogic.gdx.utils.JsonWriter;
import java.util.ArrayList;
import java.util.function.*;
import java.nio.file.StandardCopyOption;
import official.sketchbook.engine.world_gen.blueprint.NodeDrawing;
import official.sketchbook.engine.world_gen.blueprint.BlueprintImages;


import static official.sketchbook.engine.editor.EditorTheme.*;

/** Navegação e inspeção de documentos, sem dependência de objetos do jogo ou do Box2D. */
public final class EditorWorkspace extends Table {
    private final EditorTheme theme;
    private final FileHandle blueprints;
    private final ProjectBrowser browser;
    private final Table palette = new Table();
    private final Table hierarchy = new Table(), properties = new Table(), tabs = new Table();
    private final ArrayList<EditorDocument> documents = new ArrayList<>();
    private final EditorCanvas canvas;
    private final Label status, output;
    private final TextButton step;
    private final ScrollPane tabBar;
    private EditorDocument current;
    private int untitled;
    private final BiFunction<String,Integer,JsonValue> factory;
    private final Consumer<JsonValue> run;
    private final Consumer<JsonValue> validate;
    private final Table nodeBar = new Table().left();
    private final TextButton layer;
    private EditorDocument closing;
    private String clipboardKind;
    private String copiedShape;
    private TextField editing;
    private Runnable apply;
    private boolean advanced;
    private final Table build = new Table().left();
    private EditorCanvas.Tool shownTool;
    private BlueprintGeometry shownGeometry;
    private int shownCount, shownIndex;
    private boolean shownIsolated;

    public EditorWorkspace(EditorTheme theme, FileHandle blueprints, String[] assets, Runnable exit,
                           BiFunction<String,Integer,JsonValue> factory, Consumer<JsonValue> validate, Consumer<JsonValue> run) {
        this.factory=factory;
        this.validate=validate;
        this.run=run;
        this.theme = theme;
        this.blueprints = blueprints;
        browser = new ProjectBrowser(theme,blueprints,assets,this::open,this::addImage);
        canvas = new EditorCanvas(theme, this::updateStatus, this::inspect);
        status = label("", MUTED);
        output = label("", MUTED);
        output.setEllipsis(true);
        setFillParent(true);
        setBackground(theme.strip);

        Table menu = bar();
        menu.add(label("DEEP WATERS", ACCENT)).pad(PAD);
        menu.add(button("Novo", this::newDocument));
        menu.add(button("Abrir", browser::focusSearch));
        menu.add(button("Terreno",this::terrain));
        menu.add(button("Salvar", () -> save(false)));
        menu.add(button("Cópia", () -> save(true)));
        menu.add(button("Desfazer",()->history(false))).padLeft(PAD);
        menu.add(button("Refazer",()->history(true)));
        menu.add().expandX();
        menu.add(button("Atalhos",this::shortcuts));
        var test=button("Testar   F5", this::launch);
        highlight(test);
        menu.add(test).padLeft(GAP).padRight(GAP);
        menu.add(button("Menu", exit));
        add(scroll(menu)).growX().height(ROW+PAD).row();

        Table left = new Table();
        left.add(split(browser, panel("HIERARQUIA", hierarchy), true, .54f)).grow();
        Table center = new Table();
        tabBar = scroll(tabs);
        center.add(tabBar).growX().height(ROW + GAP).row();
        center.add(scroll(nodeBar)).growX().height(ROW + GAP).row();
        build.setBackground(theme.panel);
        center.add(scroll(build)).growX().height(ROW + GAP).row();
        center.add(canvas).grow().row();
        Table tools = bar();
        layer=button("Tudo",this::cycleLayer);
        tools.add(layer);
        tools.add(button("Grade", canvas::toggleGrid));
        step = button("Step", canvas::cycleGrid);
        tools.add(step);
        tools.add(button("Enquadrar", canvas::reset));
        tools.add(button("Avançado",()->{
            advanced=!advanced;
            inspect(current.selection);
        }));
        center.add(scroll(tools)).growX().height(ROW + GAP).row();
        var right = split(panel("PROPRIEDADES",properties),panel("PALETA RGB",palette),true,.61f);
        add(split(left, split(center, right, false, .73f), false, .22f)).grow().row();

        Table footer = bar();
        footer.add(output).minWidth(0).growX().padLeft(PAD);
        footer.add(status).pad(PAD);
        add(footer).growX();

        addListener(new InputListener() {
            @Override public boolean keyDown(InputEvent event, int key) {
                boolean ctrl=Gdx.input.isKeyPressed(Input.Keys.CONTROL_LEFT)
                    || Gdx.input.isKeyPressed(Input.Keys.CONTROL_RIGHT);
                boolean shift=Gdx.input.isKeyPressed(Input.Keys.SHIFT_LEFT)
                    || Gdx.input.isKeyPressed(Input.Keys.SHIFT_RIGHT);
                if (event.getTarget() instanceof TextField) {
                    if (key==Input.Keys.ESCAPE) {
                        editing=null;
                        getStage().setKeyboardFocus(EditorWorkspace.this);
                        inspect(current.selection);
                    } else if (key==Input.Keys.ENTER) {
                        if (browser.isSearch(event.getTarget())) browser.openSearch();
                        else finishEdit();
                        getStage().setKeyboardFocus(EditorWorkspace.this);
                    } else if (ctrl && key==Input.Keys.S) {
                        finishEdit();
                        save(shift);
                    } else return false;
                    return true;
                }
                if (ctrl) {
                    switch(key) {
                        case Input.Keys.Z -> history(shift);
                        case Input.Keys.Y -> history(true);
                        case Input.Keys.S -> save(shift);
                        case Input.Keys.I -> importImage();
                        case Input.Keys.N -> newDocument();
                        case Input.Keys.W -> close(current);
                        case Input.Keys.O, Input.Keys.F -> browser.focusSearch();
                        case Input.Keys.TAB -> select(documents.get(Math.floorMod(documents.indexOf(current)
                            +(shift?-1:1),documents.size())));
                        case Input.Keys.C -> copySelected();
                        case Input.Keys.V -> paste();
                        case Input.Keys.D -> { if (copySelected()) paste(); }
                        default -> { return false; }
                    }
                    return true;
                }
                boolean draft=canvas.tool==EditorCanvas.Tool.POLYGON;
                switch(key) {
                    case Input.Keys.LEFT,Input.Keys.RIGHT,Input.Keys.UP,Input.Keys.DOWN -> {
                        if (!draft) return false;
                        int step=shift?current.grid:1;
                        int dx=key==Input.Keys.LEFT?-step:key==Input.Keys.RIGHT?step:0;
                        int dy=key==Input.Keys.DOWN?-step:key==Input.Keys.UP?step:0;
                        canvas.draft.nudge(dx,dy);
                    }
                    case Input.Keys.ENTER -> finishHull();
                    case Input.Keys.BACKSPACE,Input.Keys.FORWARD_DEL -> {
                        if (draft) canvas.draft.remove(key==Input.Keys.BACKSPACE);
                        else removeSelected();
                    }
                    case Input.Keys.P, Input.Keys.H -> polygon();
                    case Input.Keys.X -> mirror(true);
                    case Input.Keys.Y -> mirror(false);
                    case Input.Keys.ESCAPE,Input.Keys.V -> {
                        if (key==Input.Keys.ESCAPE && canvas.tool==EditorCanvas.Tool.SELECT) exit.run();
                        else {
                            canvas.tool=EditorCanvas.Tool.SELECT;
                            message("Selecionar",false);
                        }
                    }
                    case Input.Keys.F1 -> shortcuts();
                    case Input.Keys.F5 -> launch();
                    case Input.Keys.W -> tool(EditorCanvas.Tool.WALL);
                    case Input.Keys.R -> tool(EditorCanvas.Tool.ROOM);
                    case Input.Keys.D -> tool(EditorCanvas.Tool.DOOR);
                    case Input.Keys.HOME,Input.Keys.F -> canvas.reset();
                    case Input.Keys.G -> canvas.toggleGrid();
                    case Input.Keys.EQUALS, Input.Keys.PLUS -> canvas.zoom(-1);
                    case Input.Keys.MINUS -> canvas.zoom(1);
                    default -> { return false; }
                }
                return true;
            }
        });
        // ScrollPane mantém o foco após um clique. A roda deve seguir o painel sob o ponteiro.
        addCaptureListener(new InputListener() {
            @Override public boolean touchDown(InputEvent event,float x,float y,int pointer,int button) {
                if (editing!=null && event.getTarget()!=editing) finishEdit();
                if (!(event.getTarget() instanceof TextField)) getStage().setKeyboardFocus(EditorWorkspace.this);
                return false;
            }
            @Override public boolean mouseMoved(InputEvent event, float x, float y) {
                event.getStage().setScrollFocus(event.getTarget().firstAscendant(ScrollPane.class));
                return false;
            }
        });
        newDocument();
        refresh();
    }

    private Table bar() {
        Table table = new Table().left();
        table.setBackground(theme.panel);
        return table;
    }

    private SplitPane split(Actor first, Actor second, boolean vertical, float amount) {
        SplitPane pane = new SplitPane(first, second, vertical, theme);
        pane.setMinSplitAmount(.12f);
        pane.setMaxSplitAmount(.88f);
        pane.setSplitAmount(amount);
        return pane;
    }

    private ScrollPane scroll(Table table) {
        var pane = new ScrollPane(table, theme);
        pane.setFlickScroll(false);
        pane.setOverscroll(false, false);
        pane.setFadeScrollBars(false);
        pane.setScrollbarsOnTop(true);
        return pane;
    }

    private Table panel(String title, Table content) {
        Table panel = bar();
        panel.add(label(title, MUTED)).left().pad(PAD).row();
        content.top().left().pad(GAP);
        panel.add(scroll(content)).grow();
        return panel;
    }

    private Label label(String text, com.badlogic.gdx.graphics.Color color) {
        Label label = new Label(text, theme);
        label.setColor(color);
        return label;
    }

    private TextButton button(String text, Runnable action) {
        TextButton button = new TextButton(text, theme);
        button.pad(GAP, PAD, GAP, PAD);
        button.addListener(new ClickListener() {
            @Override public void clicked(InputEvent event, float x, float y) {
                button.setChecked(false);
                action.run();
            }
        });
        return button;
    }

    private void highlight(TextButton button) {
        var style=new TextButton.TextButtonStyle(button.getStyle());
        style.up=theme.active;
        style.fontColor=ACCENT;
        button.setStyle(style);
    }

    private void toolButton(String title, EditorCanvas.Tool mode, Runnable action) {
        var button=button(title,action);
        if (shownTool==mode) highlight(button);
        build.add(button);
    }

    @Override public void act(float delta) {
        if (shownTool!=canvas.tool) {
            shownTool=canvas.tool;
            build.clearChildren();
            if (shownTool==EditorCanvas.Tool.POLYGON) {
                toolButton("Concluir",shownTool,this::finishHull);
                build.add(button("Espelhar X",()->mirror(true)));
                build.add(button("Espelhar Y",()->mirror(false)));
                build.add(button("Cancelar",this::selectTool));
            } else {
                toolButton("Selecionar",EditorCanvas.Tool.SELECT,this::selectTool);
                build.add(button("+ Imagem",this::importImage));
                if (!current.geometry.terrain) {
                    toolButton("Casco",EditorCanvas.Tool.POLYGON,this::polygon);
                    toolButton("Parede",EditorCanvas.Tool.WALL,()->tool(EditorCanvas.Tool.WALL));
                    toolButton("Área seca",EditorCanvas.Tool.ROOM,()->tool(EditorCanvas.Tool.ROOM));
                    toolButton("Porta",EditorCanvas.Tool.DOOR,()->tool(EditorCanvas.Tool.DOOR));
                }
            }
        }
        super.act(delta);
    }

    private void selectTool() {
        canvas.tool=EditorCanvas.Tool.SELECT;
        message("Selecione uma forma ou um componente na hierarquia",false);
    }

    private void shortcuts() {
        properties.clearChildren();
        field("Arquivo","Ctrl+N  Novo\nCtrl+O  Abrir JSON\nCtrl+I  Imagem\nCtrl+F  Buscar\nCtrl+S  Salvar\nCtrl+Shift+S  Cópia\nCtrl+Tab  Mudar aba\nCtrl+W  Fechar aba");
        field("Editar","Ctrl+Z  Desfazer\nCtrl+Y  Refazer\nCtrl+C / V  Copiar / colar\nCtrl+D  Duplicar\nDel  Apagar seleção");
        field("Casco","H  Desenhar\nArraste ou use setas\nShift+setas  Grade\nX / Y  Espelhar\nBackspace  Tirar último\nEnter  Concluir\nEsc  Cancelar");
        field("Ferramentas","V  Selecionar\nW  Parede\nR  Área seca\nD  Porta\nG  Grade\nF  Enquadrar\n+ / -  Zoom");
        field("Jogar","F5  Testar em memória");
    }

    private void history(boolean forward) {
        if (canvas.tool==EditorCanvas.Tool.POLYGON) canvas.draft.restore(forward);
        else if (current.restore(forward)) select(current);
        else return;
        message(forward?"Refeito":"Desfeito",false);
    }

    private void mirror(boolean horizontal) {
        if (canvas.mirror(horizontal))
            message(horizontal?"Casco invertido à esquerda e à direita":"Casco invertido acima e abaixo",false);
        else message("Desenhe ou cole um casco neste node",true);
    }

    private boolean copySelected() {
        var value=current.selection;
        if (value==null || current.geometry.node==null) return false;
        if (value==current.geometry.node || (value.parent!=null && "exterior".equals(value.parent.name)))
            value=current.geometry.node.get("exterior");
        String kind=value==null?null:"exterior".equals(value.name)?"exterior":value.parent==null?null:value.parent.name;
        if (kind==null || !java.util.Set.of("component_list","fixtures","interiors","images","exterior","part_list").contains(kind)
            || value.size==0) {
            message("Selecione um casco, componente, parede, área ou parte",true);
            return false;
        }
        clipboardKind=kind;
        copiedShape=value.toJson(JsonWriter.OutputType.json);
        message("Copiado. Use Ctrl+V no node de destino",false);
        return true;
    }

    private void paste() {
        var g=current.geometry;
        if (g.node==null || copiedShape==null || canvas.tool==EditorCanvas.Tool.POLYGON) return;
        var item=new com.badlogic.gdx.utils.JsonReader().parse(copiedShape);
        if (g.terrain && !"images".equals(clipboardKind)) return;
        switch (clipboardKind) {
            case "images" -> {
                BlueprintGeometry.put(item,"offset_x",BlueprintGeometry.x(item)+current.grid);
                BlueprintGeometry.list(g.node,"images").addChild(item);
            }
            case "component_list" -> {
                item.get("id").set(java.util.UUID.randomUUID().toString());
                item.remove("groups");
                BlueprintGeometry.list(g.node,clipboardKind).addChild(item);
            }
            case "exterior" -> {
                g.node.remove("exterior");
                g.node.addChild("exterior",item);
            }
            case "part_list" -> {
                var parts=g.node.get("part_list");
                int id=1;
                for (var part:parts) id=Math.max(id,part.getInt("id")+1);
                item.get("id").set((long)id,null);
                BlueprintGeometry.put(item,"offset_x",BlueprintGeometry.x(item)+current.grid);
                parts.addChild(item);
            }
            case "fixtures","interiors" -> {
                String key="fixtures".equals(clipboardKind)?"offset_x":"x";
                BlueprintGeometry.put(item,key,item.getFloat(key,0)+current.grid);
                BlueprintGeometry.list(g.part,clipboardKind).addChild(item);
            }
        }
        g.rebuild();
        changed(item);
    }

    private void updateStatus() {
        status.setText(canvas.status());
        step.setText(current.grid + " px");
    }

    private void message(String text, boolean error) {
        output.setText(text);
        output.setColor(error ? ERROR : MUTED);
    }

    private void refresh() {
        browser.refresh();
    }

    private void terrain() {
        try {
            var data=factory.apply("terrain",0);
            var file=blueprints.child(data.remove("path").asString());
            for (var doc:documents) if (file.equals(doc.source)) { select(doc); return; }
            var preview=data.remove("preview");
            var doc=new EditorDocument(data.getString("tag"),file.exists()?file:null,data,factory);
            if (!doc.geometry.terrain || doc.root.getInt("room_id")!=data.getInt("room_id"))
                throw new IllegalArgumentException("Sala incompatível");
            doc.source=file;
            for (var r:preview) {
                float w=r.getFloat("width"),h=r.getFloat("height");
                var rect=new com.badlogic.gdx.math.Rectangle(r.getFloat("offset_x")-w/2,r.getFloat("offset_y")-h/2,w,h);
                doc.blocks.add(rect);
                doc.terrainBounds.merge(rect);
            }
            documents.add(doc);
            select(doc);
        } catch (RuntimeException e) { message("Terreno - "+e.getMessage(),true); }
    }

    private void importImage() {
        browser.focusImages();
        message("Escolha um asset, arraste um arquivo ou cole o caminho e pressione Enter",false);
    }

    private void addImage(String key) {
        if (current.geometry.node==null || !ready()) return;
        var image=BlueprintImages.get(key);
        if (image==null) { message("Imagem indisponível - "+key,true); return; }
        canvas.addImage(key,image.getWidth(),image.getHeight());
        message("Arraste a imagem ou ajuste posição, tamanho e rotação nas propriedades",false);
    }

    public void open(FileHandle file) {
        if (BlueprintImages.supported(file)) {
            try {
                String key=BlueprintImages.importFile(file);
                browser.refresh();
                addImage(key);
            } catch (RuntimeException error) { message("Imagem inválida - "+file.name(),true); }
            return;
        }
        if (!file.extension().equalsIgnoreCase("json")) { message("Use PNG, JPG, BMP, TGA ou JSON",true); return; }
        for (EditorDocument doc : documents) {
            if (doc.source!=null && file.file().equals(doc.source.file())) {
                select(doc);
                return;
            }
        }
        try {
            var doc = new EditorDocument(file.name(), file,null,factory);
            if (doc.geometry.terrain) { terrain(); return; }
            if (!doc.root.has("nodes") || !doc.root.get("nodes").isArray())
                throw new IllegalArgumentException("Escolha uma blueprint com nodes");
            documents.add(doc);
            select(doc);
        } catch (RuntimeException error) {
            message("Falha ao abrir " + file.name() + " - " + error.getMessage(), true);
            Gdx.app.error("Blueprint Editor", file.path(), error);
        }
    }

    private void newDocument() {
        var doc = new EditorDocument("Novo " + ++untitled, null,factory.apply("root",untitled),factory);
        documents.add(doc);
        select(doc);
    }

    private void close(EditorDocument doc) {
        boolean draft=doc==current ? canvas.tool==EditorCanvas.Tool.POLYGON : doc.drawingHull;
        if ((doc.dirty || (draft && !doc.draft.points.isEmpty())) && closing!=doc) {
            closing=doc;
            message("Alterações não salvas. Feche de novo para descartar.",true);
            return;
        }
        closing=null;
        int index = documents.indexOf(doc);
        documents.remove(index);
        if (documents.isEmpty()) newDocument();
        else select(doc == current ? documents.get(Math.min(index, documents.size() - 1)) : current);
    }

    private void select(EditorDocument doc) {
        shownTool=null;
        current = doc;
        closing=null;
        canvas.show(doc);
        tabs.clearChildren();
        TextButton selected = null;
        for (EditorDocument item : documents) {
            String title=item.root.getString("tag",item.title);
            if (item.source!=null && item.source.nameWithoutExtension().matches(".+-[0-9]{13}")) {
                String filename=item.source.nameWithoutExtension();
                title+=" #"+filename.substring(filename.length()-6);
            }
            TextButton tab = button(title, () -> select(item));
            if (item == doc) {
                var style = new TextButton.TextButtonStyle(tab.getStyle());
                style.up = theme.active;
                style.fontColor = ACCENT;
                tab.setStyle(style);
                selected = tab;
            }
            tabs.add(tab);
            tabs.add(button("x", () -> close(item)));
        }
        tabBar.validate();
        tabs.validate();
        tabBar.scrollTo(selected.getX(), 0, selected.getWidth(), ROW);
        tabBar.updateVisualScroll();
        refreshPalette();
        inspect(doc.selection);
        if (doc.geometry.terrain) message("Arraste imagens sobre o terreno. Salve para ver no Play ou no teste do sub.",false);
        else message("Desenhe o casco ou transforme uma parede lateral em porta", false);
    }

    private void refreshNodes() {
        var g=current.geometry;
        layer.setText(g.layer==null?"Todas as camadas":displayKey(g.layer.name()));
        int count=g.nodes==null?0:g.nodes.size;
        if (shownGeometry==g && shownCount==count && shownIndex==g.index && shownIsolated==g.isolated) return;
        shownGeometry=g;
        shownCount=count;
        shownIndex=g.index;
        shownIsolated=g.isolated;
        nodeBar.clearChildren();
        if (g.nodes==null) return;
        if (g.terrain) {
            nodeBar.add(label("Terreno   /   Imagens em pixels do mundo",ACCENT)).padLeft(PAD);
            return;
        }
        nodeBar.add(button("+ Node",this::addNode));
        nodeBar.add(button("+ Parte",this::addPart));
        nodeBar.add(button("Mover node", () -> {
            if (current.geometry.node==null) return;
            current.geometry.isolated=false;
            canvas.reset();
            canvas.tool=EditorCanvas.Tool.NODE;
            refreshNodes();
            message("Arraste uma seção na montagem",false);
        }));
        nodeBar.add(button("Montagem",()->{
            canvas.tool=EditorCanvas.Tool.SELECT;
            g.isolated=false;
            canvas.reset();
            inspect(current.root);
        }));
        for(int i=0;i<g.nodes.size;i++) {
            int index=i;
            var tab=button("Node "+(i+1),()->{
                canvas.tool=EditorCanvas.Tool.SELECT;
                g.activate(index);
                g.isolated=true;
                canvas.reset();
                inspect(g.node);
            });
            if(i==g.index && g.isolated) {
                var style=new TextButton.TextButtonStyle(tab.getStyle());
                style.up=theme.active;
                style.fontColor=ACCENT;
                tab.setStyle(style);
            }
            nodeBar.add(tab);
        }
    }

    private void cycleLayer() {
        var g=current.geometry;
        if (g.terrain) {
            g.layer=g.layer==null?NodeDrawing.Layer.IMAGE:null;
            refreshNodes();
            return;
        }
        var layers=NodeDrawing.Layer.values();
        int next=g.layer==null?0:g.layer.ordinal()+1;
        g.layer=next==layers.length?null:layers[next];
        refreshNodes();
    }

    private void addNode() {
        var g=current.geometry;
        if (g.nodes==null) return;
        g.addNode();
        g.isolated=true;
        changed(g.node);
    }

    private void addPart() {
        var g=current.geometry;
        if (g.node==null) return;
        g.addPart();
        changed(g.part);
    }

    private void changed(JsonValue selection) {
        current.commit();
        current.geometry.layer=null;
        canvas.tool=EditorCanvas.Tool.SELECT;
        canvas.reset();
        inspect(selection);
    }

    private void tool(EditorCanvas.Tool tool) {
        var g=current.geometry;
        if (g.part==null) return;
        g.layer=null;
        refreshNodes();
        canvas.tool=tool;
        message(tool==EditorCanvas.Tool.DOOR ? "Clique na parede vertical que será a porta"
            : tool+"  /  Arraste um retângulo em "+g.part.getString("tag","part"),false);
    }

    private void polygon() {
        if (current.geometry.terrain) return;
        if (current.geometry.node==null) return;
        current.geometry.layer=null;
        refreshNodes();
        canvas.startPolygon();
        message("Arraste ou use as setas   /   Enter conclui   /   X e Y espelham",false);
    }

    private void finishHull() {
        if (canvas.tool!=EditorCanvas.Tool.POLYGON) return;
        if (canvas.finishPolygon()) message("Casco físico atualizado",false);
        else message("Marque pelo menos 3 pontos sem cruzar as arestas",true);
    }

    private boolean ready() {
        if (canvas.tool!=EditorCanvas.Tool.POLYGON) return true;
        finishHull();
        return canvas.tool!=EditorCanvas.Tool.POLYGON;
    }

    private void launch() {
        if (current.geometry.terrain) { message("Salve o terreno e teste pela aba do submarino",false); return; }
        if (!ready()) return;
        try {
            run.accept(current.root);
        } catch (RuntimeException e) {
            message("Run: "+e.getMessage(),true);
            Gdx.app.error("Editor", "Test failed", e);
        }
    }

    private void save(boolean copy) {
        if (!ready()) return;
        try {
            if (current.geometry.terrain && copy) { message("Uma camada por sala. Use Salvar.",false); return; }
            if (!current.geometry.terrain) validate.accept(current.root);
            var root=blueprints.file().toPath();
            var tag=current.root.getString("tag");
            if (tag.isBlank() || !tag.matches("[\\p{L}\\p{N} _-]+"))
                throw new IllegalArgumentException("Use letras, números, espaço, hífen ou sublinhado");
            String json=current.root.prettyPrint(JsonWriter.OutputType.json,100);
            if (current.geometry.terrain && !current.source.exists()) {
                var path=current.source.file().toPath();
                Files.createDirectories(path.getParent());
                Files.writeString(path,json,StandardOpenOption.CREATE_NEW);
                message("Terreno salvo",false);
            } else if (copy || current.source==null) {
                var folder=Files.createDirectories(root.resolve("drafts"));
                var path=folder.resolve(tag+"-"+System.currentTimeMillis()+".json");
                Files.writeString(path,json,StandardOpenOption.CREATE_NEW);
                if (!copy) current.source=blueprints.child("drafts").child(path.getFileName().toString());
                message("Salvo "+path.getFileName(),false);
            } else {
                var path=current.source.file().toPath();
                if (Files.readString(path).equals(json)) {
                    current.markSaved();
                    updateStatus();
                    message("Sem alterações",false);
                    return;
                }
                var backup=Files.createDirectories(root.resolveSibling("blueprint_backups"));
                String key=java.util.UUID.nameUUIDFromBytes(path.toRealPath().toUri().toASCIIString()
                    .getBytes(java.nio.charset.StandardCharsets.UTF_8)).toString();
                Files.copy(path,backup.resolve(key+".bak"),StandardCopyOption.REPLACE_EXISTING);
                var temp=Files.createTempFile(path.getParent(),"blueprint-",".tmp");
                try {
                    Files.writeString(temp,json);
                    Files.move(temp,path,StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);
                } finally {
                    Files.deleteIfExists(temp);
                }
                message("Salvo "+current.source.name()+" com backup",false);
            }
            if (!copy) current.markSaved();
            updateStatus();
            refresh();
        } catch (java.io.IOException | RuntimeException error) {
            message("Save: "+error.getMessage(),true);
            Gdx.app.error("Blueprint Editor","Save failed",error);
        }
    }

    private String displayKey(String key) {
        return switch(key) {
            case "tag" -> "Nome";
            case "component_list" -> "Componentes";
            case "part_list" -> "Partes";
            case "fixtures" -> "Colisões internas";
            case "exterior" -> "Casco externo";
            case "interiors" -> "Áreas secas";
            case "offset_x" -> "Posição X";
            case "offset_y" -> "Posição Y";
            case "rotation" -> "Rotação (graus)";
            case "width" -> "Largura";
            case "height" -> "Altura";
            case "base_mass" -> "Massa (kg)";
            case "close_time" -> "Fechar após (s)";
            case "can_interact" -> "Permitir interação";
            case "open" -> "Aberta";
            case "trigger_fix_data" -> "Área de interação";
            case "fix_data" -> "Colisão";
            case "EXTERIOR" -> "Casco";
            case "INTERIOR" -> "Interior";
            case "asset" -> "Arquivo";
            case "images","IMAGE" -> "Imagens";
            case "DEVICE" -> "Equipamento";
            case "WALL" -> "Parede";
            default -> key;
        };
    }

    private String name(JsonValue value) {
        if (value.has("asset")) return value.getString("asset").replaceFirst("^.*/","").replaceFirst("-[a-f0-9-]{36}\\.",".");
        if (value==current.root) return value.getString("tag",current.title);
        if (value.name!=null) return displayKey(value.name);
        String title=value.getString("name",value.getString("tag",value.getString("__type","Item"))).replace("vehicle_","");
        String id=value.getString("id","");
        if (id.length()>22) id=id.substring(0,8)+"..."+id.substring(id.length()-4);
        if (value.has("width") && value.has("height"))
            title=Math.round(value.getFloat("width"))+" x "+Math.round(value.getFloat("height"))+" px";
        return id.isEmpty()?title:title+"  #"+id;
    }

    private void inspect(JsonValue value) {
        if (value==null) return;
        var g=current.geometry;
        for(var v=value;v!=null;v=v.parent) {
            if (v.parent==g.nodes && g.nodes!=null && v!=g.node) {
                for(int i=0;i<g.nodes.size;i++) if (g.nodes.get(i)==v) g.activate(i);
                if (g.isolated) canvas.reset();
            }
        }
        for(var v=value;v!=null;v=v.parent)
            if (v.parent!=null && "part_list".equals(v.parent.name)) g.part=v;
        current.selection=value;
        updateStatus();
        if (!g.terrain && value==g.node) message("Node "+(g.index+1)+(g.isolated?"   /   Local":"   /   Montagem"),false);
        refreshNodes();
        hierarchy.clearChildren();
        properties.clearChildren();
        if (value.parent!=null && !g.terrain) hierarchy.add(button("< "+name(value.parent),()->inspect(value.parent))).left().row();
        String nodeName=g.terrain?"Terreno":"Node "+(g.index+1);
        hierarchy.add(label(value==g.node ? nodeName : name(value),ACCENT)).left().pad(GAP).row();
        if (g.node!=null && value!=g.node) hierarchy.add(button(nodeName,()->inspect(g.node))).left().row();
        if (g.node!=null && value.parent!=null && "component_list".equals(value.parent.name)) {
            properties.add(button("Copiar componente",this::copySelected)).left().row();
        }
        if ("vehicle_door".equals(value.getString("__type",""))) message("Porta selecionada. Use a tecla de interação no jogo",false);

        if (value==g.node && value.has("images")) {
            for (var image:value.get("images")) hierarchy.add(button(name(image),()->inspect(image))).left().row();
        }
        if (g.terrain && value==g.node) return;
        if (value==g.node) {
            if (current.root.has("tag")) input("Nome da blueprint",current.root.get("tag"));
            if ("component_list".equals(clipboardKind)) properties.add(button("Colar componente",this::paste)).left().row();
            for (var p : value.get("part_list"))
                hierarchy.add(button(name(p),()->inspect(p))).left().row();
            if (value.has("component_list")) for (var c : value.get("component_list"))
                hierarchy.add(button(name(c),()->inspect(c))).left().row();
        }
        if (g.node!=null && value.parent!=null && "exterior".equals(value.parent.name)) {
            properties.add(button("Dividir aresta",this::splitEdge)).left().row();
        }
        if ("exterior".equals(value.name)) {
            properties.add(button("Espelhar X",()->mirror(true))).left().row();
            properties.add(button("Espelhar Y",()->mirror(false))).left().row();
        }
        if (canRemove(value)) properties.add(button("Remover",this::removeSelected)).left().row();
        if (value==g.node || value==g.part) {
            for(String key:new String[]{"offset_x","offset_y","rotation"}) {
                if (value==g.part && key.equals("rotation")) continue;
                if (!value.has(key)) BlueprintGeometry.put(value,key,0);
            }
        }
        int index=0;
        for (JsonValue child:value) {
            String key=value.isArray()?"[" + index++ + "]":child.name;
            if (value==g.node && "images".equals(key)) continue;
            if ("asset".equals(key)) { field("Imagem",name(value)); continue; }
            if ("colors".equals(key) || "palette".equals(key)) continue;
            if (!advanced && (key.endsWith("trigger_fix_data") || child.isObject() && child.getBoolean("is_sensor",false))) continue;
            if (!advanced && "exterior".equals(key) && child.size==0) continue;
            if (!advanced && switch(key) {
                case "__type","category_bit","mask_bit","density","restitution","friction","is_circle",
                    "is_sensor","wiring","can_interact_by_wire" -> true;
                default -> false;
            }) continue;
            if (!advanced && value==g.node && ("part_list".equals(key)||"component_list".equals(key))) continue;
            if (child.isValue()) {
                if (g.nodes==null || "__type".equals(key) || "id".equals(key) || child.isNull()) field(key,child.asString());
                else input(displayKey(key),child);
            } else {
                String title=value.isArray()?key+" "+name(child):displayKey(key);
                if (child.isArray()) title+=" ("+child.size+")";
                hierarchy.add(button("> "+title,()->inspect(child))).left().row();
            }
        }
        if (g.node!=null && value.parent!=null && "palette".equals(value.parent.name)) {
            for (var layer:NodeDrawing.Layer.values()) if (layer!=NodeDrawing.Layer.IMAGE)
                properties.add(button("Aplicar em "+displayKey(layer.name()),()->assignColor(layer,value))).left().row();
        }
    }

    private boolean canRemove(JsonValue v) {
        if (current.geometry.node==null || v.parent==null || v.parent.name==null) return false;
        return switch(v.parent.name) {
            case "fixtures","part_list" -> v.parent.size>1;
            case "nodes" -> v.parent.size>1 && (!v.has("component_list") || v.get("component_list").size==0);
            case "component_list" -> !referenced(current.root,v,v.getString("id",""));
            case "palette" -> !java.util.Set.of("EXTERIOR","INTERIOR","WALL","DEVICE").contains(v.getString("id"))
                && !referenced(current.root,v,v.getString("id"));
            case "interiors","images" -> true;
            case "exterior" -> v.parent.size>3;
            default -> false;
        };
    }

    private boolean referenced(JsonValue value,JsonValue device,String id) {
        if (value==device) return false;
        if (value.isString()) return value.asString().equals(id);
        for (var child=value.child;child!=null;child=child.next)
            if (referenced(child,device,id)) return true;
        return false;
    }

    private void removeSelected() {
        var v=current.selection;
        if (!canRemove(v)) return;
        var g=current.geometry;
        var parent=v.parent;
        int index=0;
        for(var item=parent.child;item!=v;item=item.next) index++;
        if ("exterior".equals(parent.name)) {
            var trial=new com.badlogic.gdx.utils.JsonReader().parse(parent.toJson(JsonWriter.OutputType.json));
            trial.remove(index);
            if (!BlueprintGeometry.valid(trial)) {
                message("As arestas se cruzam",true);
                return;
            }
        }
        parent.remove(index);
        if ("palette".equals(parent.name)) refreshPalette();
        if(parent==g.nodes) {
            g.drawings.remove(index);
            g.activate(0);
        } else if(v==g.part) g.part=parent.get(0);
        g.rebuild();
        changed(g.node);
    }

    private void splitEdge() {
        var v=current.selection;
        var polygon=v.parent;
        var next=v.next==null?polygon.child:v.next;
        var midpoint=BlueprintGeometry.point((v.getFloat("x")+next.getFloat("x"))/2,
            (v.getFloat("y")+next.getFloat("y"))/2);
        var replacement=new JsonValue(JsonValue.ValueType.array);
        for (var vertex : polygon) {
            replacement.addChild(BlueprintGeometry.point(vertex.getFloat("x"),vertex.getFloat("y")));
            if (vertex==v) replacement.addChild(midpoint);
        }
        current.geometry.node.remove("exterior");
        current.geometry.node.addChild("exterior",replacement);
        current.geometry.rebuild();
        changed(midpoint);
    }

    private void refreshPalette() {
        palette.clearChildren();
        if (current.geometry.node==null) return;
        if (current.geometry.terrain) {
            palette.add(label("Use + Imagem para decorar",MUTED)).left().pad(GAP).row();
            palette.add(label("a sala sem alterar as colisões.",MUTED)).left().pad(GAP).row();
            return;
        }
        current.geometry.updatePalette();
        for (var entry:current.root.get("palette")) {
            var swatch=new Image(theme.pixel);
            swatch.setColor(entry.getInt("r")/255f,entry.getInt("g")/255f,entry.getInt("b")/255f,1);
            var row=button(entry.getString("name"),()->inspect(entry));
            row.add(swatch).size(18).padLeft(GAP);
            palette.add(row).left().row();
        }
        palette.add(button("+ Cor",()->{
            var entry=new JsonValue(JsonValue.ValueType.object);
            entry.addChild("id",new JsonValue(java.util.UUID.randomUUID().toString()));
            entry.addChild("name",new JsonValue("Cor "+(current.root.get("palette").size+1)));
            for (String channel:new String[]{"r","g","b"}) entry.addChild(channel,new JsonValue(180));
            current.root.get("palette").addChild(entry);
            current.commit();
            refreshPalette();
            inspect(entry);
        })).left().row();
    }

    private void assignColor(NodeDrawing.Layer layer,JsonValue entry) {
        var g=current.geometry;
        if (!g.node.has("colors")) g.node.addChild("colors",new JsonValue(JsonValue.ValueType.object));
        var colors=g.node.get("colors");
        colors.remove(layer.name());
        colors.addChild(layer.name(),new JsonValue(entry.getString("id")));
        g.rebuild();
        current.commit();
        updateStatus();
        message(entry.getString("name")+" / "+layer.name()+" / Node "+(g.index+1),false);
    }

    private void field(String key,String value) {
        properties.add(label(key,MUTED)).left().pad(GAP).row();
        var text=label(String.valueOf(value),TEXT);
        text.setWrap(true);
        properties.add(text).width(156).left().padLeft(PAD).padBottom(GAP).row();
    }

    private void finishEdit() {
        if (editing==null) return;
        editing=null;
        getStage().setKeyboardFocus(this);
        apply.run();
    }

    private void input(String key,JsonValue child) {
        if (child.isBoolean()) {
            var toggle=button(key+"  "+(child.asBoolean()?"Sim":"Não"),()->{
                child.set(!child.asBoolean());
                current.commit();
                current.geometry.rebuild();
                inspect(child.parent);
            });
            properties.add(toggle).left().row();
            return;
        }
        properties.add(label(key,MUTED)).left().padTop(GAP).row();
        TextField text=new TextField(child.asString(),theme);
        properties.add(text).width(116).height(ROW).left().row();
        text.setFocusTraversal(false);
        text.addListener(new com.badlogic.gdx.scenes.scene2d.utils.FocusListener() {
            @Override public void keyboardFocusChanged(FocusEvent event,Actor actor,boolean focused) {
                if (!focused) return;
                editing=text;
                apply=()->edit(child,text);
            }
        });
    }

    private void edit(JsonValue child,TextField text) {
        String old=child.asString(), value=text.getText().trim();
        if (value.equals(old)) return;
        try {
            boolean color=child.parent.parent==current.root.get("palette") && current.root.has("palette");
            if (color && !child.isString()) {
                int channel=Integer.parseInt(value);
                if (channel<0 || channel>255) throw new IllegalArgumentException();
                child.set(channel,null);
            } else if (child.isBoolean()) {
                if (!value.equals("true") && !value.equals("false")) throw new IllegalArgumentException();
                child.set(Boolean.parseBoolean(value));
            } else if (child.isNumber()) {
                double number=Double.parseDouble(value);
                if (!Double.isFinite(number) || Math.abs(number)>10000000) throw new IllegalArgumentException();
                if (("width".equals(child.name)||"height".equals(child.name)||"base_mass".equals(child.name)) && number<=0)
                    throw new IllegalArgumentException();
                if (number==(long)number) child.set((long)number,null);
                else child.set(number,null);
                if (!BlueprintGeometry.valid(current.geometry.node.get("exterior"))) {
                    child.set(Double.parseDouble(old),null);
                    throw new IllegalArgumentException();
                }
            } else child.set(value);
            current.commit();
            if (child==current.root.get("tag")) {
                var tab=(TextButton)tabs.getChildren().get(2*documents.indexOf(current));
                tab.setText(value);
            }
            if (color) refreshPalette();
            else if (current.geometry.node!=null) current.geometry.rebuild();
            updateStatus();
            message("Atualizado "+child.name,false);
        } catch (IllegalArgumentException error) {
            text.setText(old);
            message("Inválido "+child.name,true);
        }
    }
}
