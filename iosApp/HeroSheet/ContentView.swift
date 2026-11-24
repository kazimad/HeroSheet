import SwiftUI
import HeroSheetShared

struct ContentView: View {
    var body: some View {
        TabView {
            PlaceholderView(title: "Characters").tabItem { Text("Characters") }
            PlaceholderView(title: "Compendium").tabItem { Text("Compendium") }
            SettingsView().tabItem { Text("Settings") }
        }
    }
}

struct PlaceholderView: View {
    let title: String
    var body: some View {
        VStack(alignment: .leading) {
            Text(title).font(.largeTitle)
            Text("Coming soon")
            Spacer()
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        .padding()
    }
}
