import SwiftUI
import StickerHubCore

@main
struct StickerHubApp: App {
    private let fileStore = FileStore()

    var body: some Scene {
        WindowGroup {
            ContentView(fileStore: fileStore)
                .preferredColorScheme(.light)
        }
    }
}

struct ContentView: View {
    let fileStore: FileStore
    @State private var searchQuery = ""
    @State private var stickers: [StickerWithAsset] = []

    var body: some View {
        TabView {
            NavigationStack {
                ZStack {
                    StickerHubColors.surfaceCanvas.ignoresSafeArea()
                    if stickers.isEmpty {
                        VStack(spacing: 14) {
                            Text("Your sticker library is empty")
                                .font(.headline)
                                .foregroundStyle(StickerHubColors.textPrimary)
                            Text("Import stickers from Photos, Files, or a ZIP pack. Everything stays 100% offline on your iPhone.")
                                .font(.subheadline)
                                .foregroundStyle(StickerHubColors.textSecondary)
                                .multilineTextAlignment(.center)
                                .padding(.horizontal, 28)
                            Button("Import Stickers") {
                                // Trigger PHPickerViewController / UIDocumentPickerViewController
                            }
                            .padding(.horizontal, 24)
                            .padding(.vertical, 12)
                            .background(StickerHubColors.accentPrimaryButton)
                            .foregroundStyle(.white)
                            .clipShape(RoundedRectangle(cornerRadius: 12))
                        }
                    } else {
                        ScrollView {
                            LazyVGrid(columns: [GridItem(.adaptive(minimum: 96), spacing: 10)], spacing: 10) {
                                ForEach(stickers) { item in
                                    RoundedRectangle(cornerRadius: 12)
                                        .fill(StickerHubColors.surfaceCard)
                                        .overlay(
                                            RoundedRectangle(cornerRadius: 12)
                                                .stroke(StickerHubColors.borderHairline, lineWidth: 1)
                                        )
                                        .aspectRatio(1, contentMode: .fit)
                                }
                            }
                            .padding(16)
                        }
                    }
                }
                .navigationTitle("StickerHub")
                .searchable(text: $searchQuery, prompt: "Search stickers, packs, tags...")
            }
            .tabItem { Label("Library", systemImage: "square.grid.2x2") }

            NavigationStack {
                ZStack {
                    StickerHubColors.surfaceCanvas.ignoresSafeArea()
                    Text("Collections")
                        .foregroundStyle(StickerHubColors.textPrimary)
                }
                .navigationTitle("Collections")
            }
            .tabItem { Label("Collections", systemImage: "folder") }

            NavigationStack {
                List {
                    Section("Privacy & Offline Guarantee") {
                        Text("100% local-first. Zero telemetry, zero keystroke logging, and zero network requests.")
                            .foregroundStyle(StickerHubColors.textSecondary)
                    }
                    Section("Local Storage") {
                        Button("Clear Regenerable Caches") {
                            fileStore.clearRegenerableCaches()
                        }
                    }
                }
                .navigationTitle("Settings")
            }
            .tabItem { Label("Settings", systemImage: "gearshape") }
        }
        .tint(StickerHubColors.accentPrimaryButton)
    }
}
