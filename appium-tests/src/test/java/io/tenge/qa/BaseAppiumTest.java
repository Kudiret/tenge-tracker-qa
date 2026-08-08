package io.tenge.qa;

import io.appium.java_client.android.AndroidDriver;
import io.appium.java_client.android.options.UiAutomator2Options;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.openqa.selenium.remote.DesiredCapabilities;

import java.io.File;
import java.net.URL;
import java.time.Duration;

/**
 * Базовый класс Appium-тестов: подъём сессии и служебные команды adb.
 *
 * <p>Тесты работают с приложением как с чёрным ящиком — так же, как им
 * пользуется человек: доступа к внутренним объектам приложения нет, только
 * экран и системные команды.
 */
public abstract class BaseAppiumTest {

    protected static final String PACKAGE = "io.tenge.tracker.debug";
    protected static final String MAIN_ACTIVITY = "io.tenge.tracker.ui.MainActivity";

    protected AndroidDriver driver;

    @BeforeEach
    void startSession() throws Exception {
        String server = System.getProperty("appium.server", "http://127.0.0.1:4723");
        String apk = System.getProperty("apk.path", "");

        UiAutomator2Options options = new UiAutomator2Options()
                .setPlatformName("Android")
                .setAutomationName("UiAutomator2")
                .setDeviceName(System.getProperty("device.name", "Android Device"))
                .setAppPackage(PACKAGE)
                .setAppActivity(MAIN_ACTIVITY)
                .setNewCommandTimeout(Duration.ofSeconds(180))
                .setAutoGrantPermissions(true);

        if (!apk.isEmpty() && new File(apk).exists()) {
            options.setApp(new File(apk).getAbsolutePath());
        } else {
            options.setNoReset(true);
        }

        driver = new AndroidDriver(new URL(server), options);
        driver.manage().timeouts().implicitlyWait(Duration.ofSeconds(10));

        clearAppData();
        restartApp();
    }

    @AfterEach
    void stopSession() {
        if (driver != null) {
            driver.quit();
            driver = null;
        }
    }

    // --- служебные команды -------------------------------------------------

    /** Полный сброс данных приложения — гарантирует независимость тестов. */
    protected void clearAppData() {
        shell("pm", "clear", PACKAGE);
    }

    protected void restartApp() {
        shell("am", "start", "-n", PACKAGE + "/" + MAIN_ACTIVITY);
        driver.getPageSource(); // дождаться готовности иерархии
    }

    /** Принудительное завершение процесса — проверка сохранности данных. */
    protected void killApp() {
        shell("am", "kill", PACKAGE);
    }

    /** Включение заложенного дефекта без пересборки приложения. */
    protected void enableDefects(String codes) {
        shell("am", "broadcast", "-a", "io.tenge.SET_DEFECTS", "--es", "codes", codes);
        restartApp();
    }

    protected void pressBack() {
        driver.navigate().back();
    }

    protected void pressHome() {
        shell("input", "keyevent", "3");
    }

    protected String shell(String... command) {
        return (String) driver.executeScript(
                "mobile: shell",
                java.util.Map.of("command", command[0],
                        "args", java.util.Arrays.copyOfRange(command, 1, command.length))
        );
    }
}
