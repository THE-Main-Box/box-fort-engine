package official.sketchbook.engine.components.input_system.infra;


import official.sketchbook.engine.components.interfaces.util.Component;
import official.sketchbook.engine.util.enumerators.InputRole;

import java.util.EnumMap;
import java.util.Map;

public class InputCommandReceiverComponent implements Component {

    /// Mapa imutável de comandos indexados pela role, gerado uma única vez na criação
    private final Map<InputRole, InputCommand<?>> commandMap;

    private boolean disposed = false;

    public InputCommandReceiverComponent() {
        this.commandMap = new EnumMap<>(InputRole.class);
    }

    /// Registra um comando para uma role específica, chamado apenas durante a inicialização do objeto dono
    public void addCommand(InputRole role, InputCommand<?> command) {
        if (role == null || command == null) return;
        commandMap.put(role, command);
    }

    /// Busca tipada de um comando, evita cast manual em quem consome
    @SuppressWarnings("unchecked")
    public <T> InputCommand<T> getCommand(InputRole role) {
        return (InputCommand<T>) commandMap.get(role);
    }

    /// Verifica se o objeto possui um comando para essa role
    public boolean hasCommand(InputRole role) {
        return commandMap.containsKey(role);
    }

    @Override
    public void update(float delta) {
    }

    @Override
    public void postUpdate() {
    }

    @Override
    public void initObject() {
    }

    @Override
    public void executeDispose() {
        commandMap.clear();
    }

    @Override
    public void nullifyReferences() {

    }

    @Override
    public boolean isDisposed() {
        return disposed;
    }

    @Override
    public void setDisposed(boolean disposed) {
        this.disposed = disposed;
    }
}
