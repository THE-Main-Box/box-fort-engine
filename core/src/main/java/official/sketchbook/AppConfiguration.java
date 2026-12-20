package official.sketchbook;


public class AppConfiguration {
    /// Nome da página principal que será aberta
    public static String appName = "Deep_waters";

    /// Configuração geral da inizialização da página
    public static boolean
        fullScreen = false,     //Se abrimos em tela cheia
        maximized = false,      //Janela maximizada com a barra de título visível
        useVsync = false;       //Se usamos sincronização vertical

    /// Dados padrão de largura e altura de janela
    public static int
        windowed_width = 640,
        windowed_height = 480;

}
