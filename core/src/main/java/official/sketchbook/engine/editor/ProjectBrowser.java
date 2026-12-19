package official.sketchbook.engine.editor;

import com.badlogic.gdx.Gdx;
import official.sketchbook.engine.world_gen.blueprint.BlueprintImages;
import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.ui.*;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import com.badlogic.gdx.utils.JsonReader;
import java.util.*;
import java.util.function.Consumer;

import static official.sketchbook.engine.editor.EditorTheme.*;

/** O filtro trabalha sobre o índice, sem reler o disco durante a digitação. */
final class ProjectBrowser extends Table {
    private record Entry(String key, Button row, Runnable action, boolean asset) {}
    private Entry firstMatch;
    private final TextButton blueprints, textures;
    private final ArrayList<Entry> entries = new ArrayList<>();
    private final Table items = new Table().top().left();
    private final EditorTheme theme;
    private final FileHandle root;
    private final Consumer<FileHandle> open;
    private final TextField search;
    private final String[] assets;
    private final Consumer<String> asset;
    private final ScrollPane scroll;

    ProjectBrowser(EditorTheme theme, FileHandle root, String[] assets,
                   Consumer<FileHandle> open, Consumer<String> asset) {
        this.theme=theme;
        this.root=root;
        this.open=open;
        this.assets=assets;
        this.asset=asset;
        setBackground(theme.panel);
        search=new TextField("",theme);
        search.setName("bpSearch");
        search.setProgrammaticChangeEvents(true);
        var header=new Table();
        var tabStyle=new TextButton.TextButtonStyle(theme.get(TextButton.TextButtonStyle.class));
        tabStyle.checked=theme.active;
        tabStyle.checkedFontColor=ACCENT;
        blueprints=new TextButton("Blueprints",tabStyle);
        textures=new TextButton("Assets",tabStyle);
        new ButtonGroup<>(blueprints,textures);
        blueprints.setChecked(true);
        header.add(blueprints).padRight(GAP);
        header.add(textures).expandX().left();
        header.addListener(new ChangeListener() {
            @Override public void changed(ChangeEvent event,Actor actor) {
                if ((actor==blueprints || actor==textures) && ((Button)actor).isChecked()) filter();
            }
        });
        var refresh=new TextButton("Atualizar",theme);
        refresh.addListener(new ChangeListener() {
            @Override public void changed(ChangeEvent event,Actor actor) { refresh(); }
        });
        header.add(refresh).pad(GAP);
        add(header).growX().padLeft(PAD).row();
        search.setMessageText("Nome, ID ou caminho de arquivo");
        search.setFocusTraversal(false);
        add(search).height(ROW).minWidth(0).growX().pad(GAP).row();
        scroll=new ScrollPane(items,theme);
        scroll.setFlickScroll(false);
        scroll.setOverscroll(false,false);
        scroll.setScrollingDisabled(true,false);
        add(scroll).grow();
        search.addListener(new ChangeListener() {
            @Override public void changed(ChangeEvent event, Actor actor) { filter(); }
        });
    }

    void focusImages() {
        textures.setChecked(true);
        search.setText("");
        getStage().setKeyboardFocus(search);
    }

    void focusSearch() {
        blueprints.setChecked(true);
        getStage().setKeyboardFocus(search);
        search.selectAll();
    }

    boolean isSearch(Actor actor) { return actor==search; }

    void openSearch() {
        String path=search.getText().trim();
        if (path.isEmpty()) return;
        if (path.endsWith(".json") || BlueprintImages.supported(new FileHandle(path))) {
            var file=path.startsWith("~/") ? Gdx.files.external(path.substring(2))
                : new java.io.File(path).isAbsolute() ? Gdx.files.absolute(path) : root.child(path);
            if (file.exists() || firstMatch==null || path.contains("/")) {
                open.accept(file);
                return;
            }
        }
        if (firstMatch!=null) firstMatch.action.run();
    }

    void refresh() {
        entries.clear();
        scan(root);
        for (var file:BlueprintImages.files()) {
            if (!BlueprintImages.supported(file)) continue;
            String key="library/"+file.name();
            addEntry(file.nameWithoutExtension().replaceFirst("-[a-f0-9-]{36}$",""),"Biblioteca",key,()->asset.accept(key),true);
        }
        for (String path:assets) if (BlueprintImages.supported(new FileHandle(path)))
            addEntry(path.substring(path.lastIndexOf('/')+1),path,"",()->asset.accept(path),true);
        filter();
    }

    private void scan(FileHandle folder) {
        var files = folder.list();
        Arrays.sort(files,Comparator.comparing((FileHandle file)->file.name().equals("drafts")).thenComparing(FileHandle::name));
        for (var file:files) {
            if (file.isDirectory()) {
                scan(file);
                continue;
            }
            if (!file.extension().equalsIgnoreCase("json")) continue;
            String path=file.path().substring(root.path().length()).replaceFirst("^/","");
            String name;
            String kind;
            var ids=new StringBuilder();
            try {
                var data=new JsonReader().parse(file);
                if ("terrain".equals(data.getString("__type",""))) continue;
                if (!data.has("nodes") || !data.get("nodes").isArray()) continue;
                String tag=data.getString("tag",file.nameWithoutExtension());
                String id=data.getString("id",tag);
                name=data.getString("name",tag);
                if (!name.equals(id)) name+="  #"+id;
                collectIds(data,ids);
                int count=data.get("nodes").size;
                kind=count+(count==1?" node":" nodes");
                if (file.nameWithoutExtension().matches(".+-[0-9]{13}")) {
                    var filename=file.nameWithoutExtension();
                    name+="  #"+filename.substring(filename.length()-6);
                }
            } catch (RuntimeException invalid) {
                name=file.name();
                kind="JSON inválido";
            }
            addEntry(name,kind+"   "+path,ids.toString(),()->open.accept(file),false);
        }
    }

    private static void collectIds(com.badlogic.gdx.utils.JsonValue value,StringBuilder out) {
        for (var item=value.child; item!=null; item=item.next) {
            if ("id".equals(item.name) || "tag".equals(item.name)) out.append(' ').append(item.asString());
            else if (item.child!=null) collectIds(item,out);
        }
    }

    private void addEntry(String name,String detailText,String ids,Runnable action,boolean asset) {
        Button row=new Button(new Button.ButtonStyle(null,theme.active,null));
        row.getStyle().over=theme.strip;
        row.pad(GAP,PAD,GAP,PAD);
        Label title=new Label(name,theme);
        title.setColor(ACCENT);
        title.setWrap(true);
        Label detail=new Label(detailText.replace("/","/ "),theme);
        detail.setColor(MUTED);
        detail.setWrap(true);
        row.add(title).minWidth(0).growX().row();
        row.add(detail).minWidth(0).growX();
        row.addListener(new ChangeListener() {
            @Override public void changed(ChangeEvent event,Actor actor) {
                event.cancel();
                action.run();
            }
        });
        String key=(name+" "+detailText+ids).toLowerCase(Locale.ROOT);
        entries.add(new Entry(key,row,action,asset));
    }

    private void filter() {
        firstMatch=null;
        items.clearChildren();
        String query=search.getText().trim().toLowerCase(Locale.ROOT);
        for (var entry:entries) {
            if (entry.asset!=textures.isChecked() || !entry.key.contains(query)) continue;
            if (firstMatch==null) firstMatch=entry;
            items.add(entry.row).growX().minWidth(0).row();
        }
        if (items.getChildren().size==0) items.add(new Label("Sem resultados",theme));
        scroll.setScrollY(0);
        scroll.updateVisualScroll();
    }
}
