package official.sketchbook.game.serialization.editor.tiles;

import com.badlogic.gdx.math.MathUtils;
import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;

/** Integer coordinates in one layer's native resolution. Each gesture is a single undo step. */
public final class TileEditor {
    public enum Tool { BRUSH, ERASER, BUCKET, BUCKET_ERASER, LINE, BOX, SELECT, PASTE }
    public record Area(int x, int y, int width, int height) {
        boolean contains(int col,int row) {
            return col>=x && row>=y && col<x+width && row<y+height;
        }
        static Area between(int x,int y,int endX,int endY) {
            return new Area(Math.min(x,endX),Math.min(y,endY),Math.abs(endX-x)+1,Math.abs(endY-y)+1);
        }
    }

    private final ArrayDeque<Change> undo=new ArrayDeque<>(), redo=new ArrayDeque<>();
    private static final int MAX_HISTORY=48, MAX_INTS=4_194_304;
    private int historySize;
    private int[][] grid, clipboard;
    private int id, size=1, startX,startY,lastX,lastY;
    private Tool tool=Tool.BRUSH;
    private Area selection, moving;
    private Change change;

    private static final class Change {
        final int[][] target;
        final Map<Integer,int[]> rows=new HashMap<>();
        Change(int[][] target) { this.target=target; }
        int cost() { return rows.size()*target[0].length; }
        void swap() {
            rows.replaceAll((y,row)->{
                var current=target[y];
                target[y]=row;
                return current;
            });
        }
    }

    public void bind(int[][] layer,int tile) {
        if (layer!=grid) {
            selection=null;
            clipboard=null;
            if (tool==Tool.PASTE) tool=Tool.BRUSH;
        }
        grid=layer;
        id=tile;
    }

    public void reset() {
        bind(null,0);
        undo.clear();
        redo.clear();
        historySize=0;
        change=null;
        tool=Tool.BRUSH;
    }

    public boolean usesSize() { return tool==Tool.BRUSH || tool==Tool.ERASER || tool==Tool.LINE; }
    public int size() { return size; }
    public void size(int value) { size=MathUtils.clamp(value,1,64); }
    public Tool tool() { return tool; }
    public void tool(Tool value) {
        if (value==Tool.PASTE && clipboard==null) throw new IllegalArgumentException("Copy a selection first");
        tool=value;
        if (value!=Tool.SELECT) selection=null;
    }
    public int lineStartX() { return startX; }
    public int lineStartY() { return startY; }
    public Area selection() { return selection; }
    public Area preview(int x,int y) {
        if (tool==Tool.BOX && change!=null) return Area.between(startX,startY,x,y);
        int span=usesSize() ? size:1;
        int left=x-(span-1)/2, bottom=y-(span-1)/2;
        int width=span,height=span;
        if (tool==Tool.PASTE && clipboard!=null) {
            width=clipboard[0].length;
            height=clipboard.length;
        }
        if (grid==null) return new Area(left,bottom,width,height);
        int right=Math.min(grid[0].length,left+width), top=Math.min(grid.length,bottom+height);
        left=Math.max(0,left);
        bottom=Math.max(0,bottom);
        return new Area(left,bottom,Math.max(0,right-left),Math.max(0,top-bottom));
    }

    private boolean inside(int x,int y) {
        return grid!=null && y>=0 && x>=0 && y<grid.length && x<grid[0].length;
    }

    private void put(int x,int y,int tile) {
        if (!inside(x,y) || grid[y][x]==tile) return;
        change.rows.computeIfAbsent(y,row->grid[row].clone());
        grid[y][x]=tile;
    }

    private void fill(Area a,int tile) {
        for (int y=a.y;y<a.y+a.height;y++)
            for (int x=a.x;x<a.x+a.width;x++) put(x,y,tile);
    }

    private void line(int x,int y,int endX,int endY) {
        if (x==endX && y==endY) {
            fill(preview(x,y),tool==Tool.ERASER ? 0:id);
            return;
        }
        int steps=Math.max(1,Math.max(Math.abs(endX-x),Math.abs(endY-y)));
        for (int i=0;i<=steps;i++) {
            float t=(float)i/steps;
            fill(preview(Math.round(x+(endX-x)*t),Math.round(y+(endY-y)*t)),tool==Tool.ERASER ? 0:id);
        }
    }

    private void flood(int x,int y,int tile) {
        int from=grid[y][x],width=grid[0].length;
        if (from==tile) return;
        // Horizontal runs keep the stack small even for a completely empty room.
        var runs=new ArrayDeque<Integer>();
        runs.push(y*width+x);
        while (!runs.isEmpty()) {
            int cell=runs.pop();
            x=cell%width;
            y=cell/width;
            if (grid[y][x]!=from) continue;
            while (x>0 && grid[y][x-1]==from) x--;
            boolean above=false,below=false;
            for (;x<width && grid[y][x]==from;x++) {
                put(x,y,tile);
                boolean up=y+1<grid.length && grid[y+1][x]==from;
                boolean down=y>0 && grid[y-1][x]==from;
                if (up && !above) runs.push((y+1)*width+x);
                if (down && !below) runs.push((y-1)*width+x);
                above=up;
                below=down;
            }
        }
    }

    public void begin(int x,int y) {
        if (!inside(x,y)) return;
        change=new Change(grid);
        startX=lastX=x;
        startY=lastY=y;
        moving=null;
        switch (tool) {
            case BRUSH,ERASER -> line(x,y,x,y);
            case BUCKET,BUCKET_ERASER -> flood(x,y,tool==Tool.BUCKET ? id : 0);
            case SELECT -> {
                if (selection!=null && selection.contains(x,y)) moving=selection;
                else selection=Area.between(x,y,x,y);
            }
            case PASTE -> paste(clipboard,x,y);
            default -> {}
        }
    }

    public void drag(int x,int y) {
        if (change==null) return;
        if (!inside(x,y)) {
            if (tool==Tool.BRUSH || tool==Tool.ERASER) lastX=-1;
            return;
        }
        if (tool==Tool.BRUSH || tool==Tool.ERASER) {
            if (lastX<0) line(x,y,x,y);
            else line(lastX,lastY,x,y);
        } else if (tool==Tool.SELECT) {
            if (moving==null) selection=Area.between(startX,startY,x,y);
            else selection=new Area(MathUtils.clamp(moving.x+x-startX,0,grid[0].length-moving.width),
                MathUtils.clamp(moving.y+y-startY,0,grid.length-moving.height),moving.width,moving.height);
        }
        lastX=x;
        lastY=y;
    }

    public boolean end() {
        if (change==null) return false;
        if (tool==Tool.LINE) line(startX,startY,lastX,lastY);
        if (tool==Tool.BOX) fill(Area.between(startX,startY,lastX,lastY),id);
        if (moving!=null && !moving.equals(selection)) {
            var block=copyArea(moving);
            fill(moving,0);
            paste(block,selection.x,selection.y);
        }
        moving=null;
        return commit();
    }

    private int[][] copyArea(Area area) {
        var result=new int[area.height][];
        for (int i=0;i<area.height;i++) result[i]=Arrays.copyOfRange(grid[area.y+i],area.x,area.x+area.width);
        return result;
    }

    private void paste(int[][] block,int x,int y) {
        for (int i=0;i<block.length;i++) for (int j=0;j<block[i].length;j++) put(x+j,y+i,block[i][j]);
    }

    public void copy() {
        if (selection==null) throw new IllegalArgumentException("Select tiles first");
        clipboard=copyArea(selection);
    }

    public boolean replaceSelection(boolean erase) {
        if (selection==null) return false;
        change=new Change(grid);
        fill(selection,erase ? 0:id);
        return commit();
    }

    private boolean commit() {
        var done=change;
        change=null;
        if (done.rows.isEmpty()) return false;
        for (var discarded:redo) historySize-=discarded.cost();
        redo.clear();
        undo.push(done);
        historySize+=done.cost();
        while (undo.size()>MAX_HISTORY || (undo.size()>1 && historySize>MAX_INTS))
            historySize-=undo.removeLast().cost();
        return true;
    }

    public boolean history(boolean forward) {
        var from=forward ? redo:undo;
        if (change!=null || from.isEmpty()) return false;
        var entry=from.pop();
        entry.swap();
        (forward ? undo:redo).push(entry);
        selection=null;
        return true;
    }
}
