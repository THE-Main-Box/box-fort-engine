package official.sketchbook.engine.util.helper.object;

import java.util.List;

public class ListUtils {
    /**
     * Aplica filas de add/remove pendentes numa lista alvo, de forma
     * genérica e reutilizável. Só toca a lista alvo se houver algo
     * pendente. Remoção via swap-com-último-elemento (O(1) após a busca)
     * é segura aqui porque a ordem de passengerList/contributorList
     * nunca importa para o cálculo de massa.
     * <p>
     * Chamado exclusivamente fora de callbacks de física (no início de
     * update()), o que garante que a lista alvo nunca é mutada em um
     * instante em que o Box2D possa estar iterando/validando estado.
     */
    public static <T> void applyPendingUnordered(List<T> toAdd, List<T> toRemove, List<T> target) {
        if (toRemove.isEmpty() && toAdd.isEmpty()) return;

        for (int i = 0; i < toRemove.size(); i++) {
            removeUnordered(target, toRemove.get(i));
        }
        toRemove.clear();

        for (int i = 0; i < toAdd.size(); i++) {
            T item = toAdd.get(i);
            if (!target.contains(item)) {
                target.add(item);
            }
        }
        toAdd.clear();
    }

    /**
     * Remove trocando pelo último elemento e removendo o último índice:
     * O(n) de busca + O(1) de remoção, em vez de O(n) busca + O(n) shift
     * do ArrayList.remove(Object) padrão. Seguro porque a ordem da lista
     * nunca é significativa para passageiros/contribuintes.
     */
    public static <T> void removeUnordered(List<T> list, T item) {
        int index = list.indexOf(item);
        if (index < 0) return;

        int lastIndex = list.size() - 1;
        if (index != lastIndex) {
            list.set(index, list.get(lastIndex));
        }
        list.remove(lastIndex);
    }
}
