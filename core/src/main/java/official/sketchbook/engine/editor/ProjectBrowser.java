package official.sketchbook.engine.editor;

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
    private record Entry(String name, String detail, String ids, Runnable open) {}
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
        search.setMessageText("Buscar nome, ID ou arquivo");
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

    void focusSearch() {
        getStage().setKeyboardFocus(search);
        search.selectAll();
    }

    void refresh() {
        entries.clear();
        scan(root);
        for (String path:assets)
            entries.add(new Entry(path.substring(path.lastIndexOf('/')+1),path,"",()->asset.accept(path)));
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
                String tag=data.getString("tag",file.nameWithoutExtension());
                String id=data.getString("id",tag);
                name=data.getString("name",tag);
                if (!name.equals(id)) name+="  #"+id;
                collectIds(data,ids);
                if (data.has("nodes")) {
                    int count=data.get("nodes").size;
                    kind=count+(count==1?" node":" nodes");
                } else kind=data.getString("__type","JSON");
                if (file.nameWithoutExtension().matches(".+-[0-9]{13}")) {
                    var filename=file.nameWithoutExtension();
                    name+="  #"+filename.substring(filename.length()-6);
                }
            } catch (RuntimeException invalid) {
                name=file.name();
                kind="JSON inválido";
            }
            entries.add(new Entry(name,kind+"   "+path,ids.toString(),()->open.accept(file)));
        }
    }

    private static void collectIds(com.badlogic.gdx.utils.JsonValue value,StringBuilder out) {
        for (var item=value.child; item!=null; item=item.next) {
            if ("id".equals(item.name) || "tag".equals(item.name)) out.append(' ').append(item.asString());
            else if (item.child!=null) collectIds(item,out);
        }
    }

    private void filter() {
        items.clearChildren();
        String query=search.getText().trim().toLowerCase(Locale.ROOT);
        boolean files=false, textures=false;
        for (var entry:entries) {
            if (!(entry.name+" "+entry.detail+entry.ids).toLowerCase(Locale.ROOT).contains(query)) continue;
            boolean texture = entry.detail.startsWith("textures/");
            if (texture ? !textures : !files) {
                var group=new Label(texture?"ASSETS":"BLUEPRINTS",theme);
                group.setColor(MUTED);
                items.add(group).left().pad(PAD).row();
                if (texture) textures=true;
                else files=true;
            }
            Button row=new Button(new Button.ButtonStyle(null,theme.active,null));
            row.getStyle().over=theme.strip;
            row.pad(GAP,PAD,GAP,PAD);
            Label title=new Label(entry.name,theme);
            title.setColor(ACCENT);
            title.setWrap(true);
            Label detail=new Label(entry.detail.replace("/","/ "),theme);
            detail.setColor(MUTED);
            detail.setWrap(true);
            row.add(title).minWidth(0).growX().row();
            row.add(detail).minWidth(0).growX();
            row.addListener(new ChangeListener() {
                @Override public void changed(ChangeEvent event,Actor actor) {
                    event.cancel();
                    entry.open.run();
                }
            });
            items.add(row).growX().minWidth(0).row();
        }
        if (items.getChildren().size==0) items.add(new Label("Sem resultados",theme));
        scroll.setScrollY(0);
        scroll.updateVisualScroll();
    }
}
