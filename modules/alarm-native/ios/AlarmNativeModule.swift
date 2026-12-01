import ExpoModulesCore

public class AlarmNativeModule: Module {
  public func definition() -> ModuleDefinition {
    Name("AlarmNative")
    Function("sync") { (_: [[String: Any]], _: [String: Any]) in }
    Function("dismiss") { (_: String) in }
    Function("snooze") { (_: String) in }
    Function("getRingingAlarmId") { () -> String? in
      return nil
    }
  }
}
