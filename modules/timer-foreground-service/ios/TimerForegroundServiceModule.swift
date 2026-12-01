import ExpoModulesCore

public class TimerForegroundServiceModule: Module {
  public func definition() -> ModuleDefinition {
    Name("TimerForegroundService")
    Function("start") { (_: Double) in }
    Function("pause") { }
    Function("resume") { }
    Function("stop") { }
    Function("getState") { () -> [String: Any]? in
      return nil
    }
  }
}
