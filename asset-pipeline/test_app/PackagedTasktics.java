import java.nio.file.Path;

import javafx.application.Application;

public final class PackagedTasktics {
    private PackagedTasktics() {}

    public static void main(String[] arguments) throws Exception {
        Path applicationDirectory = Path.of(PackagedTasktics.class.getProtectionDomain()
            .getCodeSource().getLocation().toURI()).getParent();
        Path gameDirectory = applicationDirectory.resolve("asset-pipeline/test_app");
        String[] gameArguments = new String[arguments.length + 1];
        gameArguments[0] = "--app=" + gameDirectory;
        System.arraycopy(arguments, 0, gameArguments, 1, arguments.length);
        Application.launch(AssetTest.class, gameArguments);
    }
}
