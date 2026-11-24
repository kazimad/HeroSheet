import SwiftUI
import HeroSheetShared

struct SettingsView: View {
    private let viewModel = SharedFactory.shared.settingsViewModel()
    @State private var keepScreenOn = true

    var body: some View {
        Form {
            Toggle("Keep screen on", isOn: $keepScreenOn)
                .onChange(of: keepScreenOn) { value in
                    viewModel.onKeepScreenOnChanged(enabled: value)
                    KeepScreenOn.shared.enabled = value
                    UIApplication.shared.isIdleTimerDisabled = value
                }
        }
        // TODO(stage 1, needs Xcode): observe viewModel.state via SKIE-generated async sequence.
    }
}
