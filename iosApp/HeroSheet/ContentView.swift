import SwiftUI
import HeroSheetShared

struct ContentView: View {
    @StateObject private var box: ViewModelBox<ContentBootstrap, ContentState> = {
        let bootstrap = SharedFactory.shared.contentBootstrap()
        bootstrap.start()
        return ViewModelBox(bootstrap, flow: bootstrap.state)
    }()

    @StateObject private var startup: ViewModelBox<StartupViewModel, StartupState> = {
        let vm = SharedFactory.shared.startupViewModel()
        return ViewModelBox(vm, flow: vm.state)
    }()

    var body: some View {
        if box.state is ContentStateReady {
            tabs
        } else if let failed = box.state as? ContentStateFailed {
            VStack { Text(tr("Could not load game content")).font(.title3); Text(failed.message) }.padding()
        } else {
            VStack { ProgressView(); Text(tr("Preparing game content…")) }
        }
    }

    private var tabs: some View {
        TabView {
            CharactersView(start: startup.state, onOpened: { startup.vm.remember(id: $0) }).tabItem { Text(tr("Characters")) }
            CompendiumView().tabItem { Text(tr("Compendium")) }
            SettingsView().tabItem { Text(tr("Settings")) }
        }
    }
}

struct PlaceholderView: View {
    let title: String
    var body: some View {
        VStack(alignment: .leading) {
            Text(title).font(.largeTitle)
            Text(tr("Coming soon"))
            Spacer()
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        .padding()
    }
}
