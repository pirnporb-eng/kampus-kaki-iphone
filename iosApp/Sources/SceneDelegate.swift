import Shared
import UIKit

/// The iPhone calls this when the app's window opens, comes to the front and goes away.
class SceneDelegate: UIResponder, UIWindowSceneDelegate {

    var window: UIWindow?
    private var delegate: AppDelegate { UIApplication.shared.delegate as! AppDelegate }

    func scene(_ scene: UIScene, willConnectTo session: UISceneSession, options: UIScene.ConnectionOptions) {
        guard let scene = scene as? UIWindowScene else { return }
        let window = UIWindow(windowScene: scene)
        window.rootViewController = MainViewController(app: delegate.app)
        window.makeKeyAndVisible()
        self.window = window
    }

    func sceneDidBecomeActive(_ scene: UIScene) {
        delegate.app.onAppOpened()
    }

    func sceneDidEnterBackground(_ scene: UIScene) {
        delegate.app.onAppLeft()
        delegate.askForWakeUp()
    }
}

/// Holds the Kotlin screens and gives the clock at the top the right colour.
class MainViewController: UIViewController {

    private let app: IosApp

    init(app: IosApp) {
        self.app = app
        super.init(nibName: nil, bundle: nil)
    }

    required init?(coder: NSCoder) {
        fatalError("This screen is only made in code")
    }

    override func viewDidLoad() {
        super.viewDidLoad()
        let screens = app.screens()
        addChild(screens)
        screens.view.frame = view.bounds
        screens.view.autoresizingMask = [.flexibleWidth, .flexibleHeight]
        view.addSubview(screens.view)
        screens.didMove(toParent: self)
        app.onStatusBarChange { [weak self] in self?.setNeedsStatusBarAppearanceUpdate() }
    }

    override var preferredStatusBarStyle: UIStatusBarStyle {
        app.areStatusBarIconsWhite ? .lightContent : .darkContent
    }
}
