import HeroSheetShared
import SwiftUI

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
            VStack { Text(tr("Could not load game content")).font(LanternFont.titleLarge); Text(failed.message) }.padding().lanternPage()
        } else {
            VStack { ProgressView(); Text(tr("Preparing game content…")) }.frame(maxHeight: .infinity).lanternPage()
        }
    }

    private var tabs: some View {
        TabView {
            CharactersView(start: startup.state, onOpened: { startup.vm.remember(id: $0) })
                .tabItem { Label(tr("Characters"), systemImage: "person.fill") }
            CompendiumView().tabItem { Label(tr("Compendium"), systemImage: "book.fill") }
            SettingsView().tabItem { Label(tr("Settings"), systemImage: "gearshape.fill") }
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
