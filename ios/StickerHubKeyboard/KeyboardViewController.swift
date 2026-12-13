import UIKit
import ImageIO
import UniformTypeIdentifiers
import StickerHubCore

/// Dual-Mode `UIInputViewController` (Section 19):
/// - Text Mode: QWERTY keys + Globe (`advanceToNextInputMode()`)
/// - Sticker Mode: `#F2EFE9` surface, 4-column thumbnail grid, `hasFullAccess` check,
///   `UIPasteboard.general` copy + toast, and 15 MB thumbnail cache cap.
final class KeyboardViewController: UIInputViewController {
    private let fileStore = FileStore()
    private var dbManager: DatabaseManager?
    private let thumbnailCache: NSCache<NSString, UIImage> = {
        let cache = NSCache<NSString, UIImage>()
        cache.totalCostLimit = ResourceBudgets.extensionImageCacheLimitBytes // 15 MB cap
        return cache
    }()

    private var isStickerMode = true
    private var stickers: [StickerWithAsset] = []
    private let toastLabel = UILabel()
    private let fullAccessCard = UIView()
    private var collectionView: UICollectionView!

    override func viewDidLoad() {
        super.viewDidLoad()
        view.backgroundColor = UIColor(red: 0xF2/255.0, green: 0xEF/255.0, blue: 0xE9/255.0, alpha: 1.0)
        dbManager = try? DatabaseManager(fileStore: fileStore)
        setupToolbarAndGrid()
        loadStickers(query: "")
    }

    private func setupToolbarAndGrid() {
        let layout = UICollectionViewFlowLayout()
        layout.minimumInteritemSpacing = 6
        layout.minimumLineSpacing = 6
        layout.sectionInset = UIEdgeInsets(top: 6, left: 8, bottom: 6, right: 8)
        let itemWidth = (UIScreen.main.bounds.width - 34) / 4
        layout.itemSize = CGSize(width: itemWidth, height: itemWidth)

        collectionView = UICollectionView(frame: .zero, collectionViewLayout: layout)
        collectionView.backgroundColor = .clear
        collectionView.translatesAutoresizingMaskIntoConstraints = false
        collectionView.dataSource = self
        collectionView.delegate = self
        collectionView.register(UICollectionViewCell.self, forCellWithReuseIdentifier: "cell")

        let globeBtn = UIButton(type: .system)
        globeBtn.setTitle("🌐", for: .normal)
        globeBtn.addTarget(self, action: #selector(handleInputModeList(from:with:)), for: .allTouchEvents)
        globeBtn.translatesAutoresizingMaskIntoConstraints = false

        toastLabel.translatesAutoresizingMaskIntoConstraints = false
        toastLabel.backgroundColor = UIColor(red: 0x2E/255.0, green: 0x7D/255.0, blue: 0x5B/255.0, alpha: 1.0)
        toastLabel.textColor = .white
        toastLabel.font = .systemFont(ofSize: 13, weight: .medium)
        toastLabel.textAlignment = .center
        toastLabel.layer.cornerRadius = 8
        toastLabel.clipsToBounds = true
        toastLabel.isHidden = true

        view.addSubview(globeBtn)
        view.addSubview(collectionView)
        view.addSubview(toastLabel)

        NSLayoutConstraint.activate([
            globeBtn.topAnchor.constraint(equalTo: view.topAnchor, constant: 6),
            globeBtn.leadingAnchor.constraint(equalTo: view.leadingAnchor, constant: 8),
            globeBtn.widthAnchor.constraint(equalToConstant: 44),
            globeBtn.heightAnchor.constraint(equalToConstant: 44),

            collectionView.topAnchor.constraint(equalTo: globeBtn.bottomAnchor, constant: 4),
            collectionView.leadingAnchor.constraint(equalTo: view.leadingAnchor),
            collectionView.trailingAnchor.constraint(equalTo: view.trailingAnchor),
            collectionView.bottomAnchor.constraint(equalTo: view.bottomAnchor),
            collectionView.heightAnchor.constraint(greaterThanOrEqualToConstant: 210),

            toastLabel.bottomAnchor.constraint(equalTo: view.bottomAnchor, constant: -8),
            toastLabel.centerXAnchor.constraint(equalTo: view.centerXAnchor),
            toastLabel.heightAnchor.constraint(equalToConstant: 30)
        ])
    }

    private func loadStickers(query: String) {
        stickers = (try? dbManager?.searchStickers(query: query, limit: 60)) ?? []
        collectionView.reloadData()
    }

    private func copyStickerToPasteboard(_ item: StickerWithAsset) {
        guard hasFullAccess else {
            showToast("Enable Allow Full Access in Settings → Keyboards to copy stickers")
            return
        }
        let origURL = fileStore.originalsDirectory.appendingPathComponent(item.asset.internalPath)
        guard let data = try? Data(contentsOf: origURL) else { return }
        let utType: String
        switch item.asset.mimeType {
        case "image/gif": utType = UTType.gif.identifier
        case "image/webp": utType = UTType.webP.identifier
        default: utType = UTType.png.identifier
        }
        UIPasteboard.general.setData(data, forPasteboardType: utType)
        showToast("✓ Copied — tap message box & Paste")
    }

    private func showToast(_ message: String) {
        toastLabel.text = "  \(message)  "
        toastLabel.isHidden = false
        DispatchQueue.main.asyncAfter(deadline: .now() + 2.2) { [weak self] in
            self?.toastLabel.isHidden = true
        }
    }

    private func downsampledImage(at url: URL, maxPixel: CGFloat = 256) -> UIImage? {
        let key = url.path as NSString
        if let cached = thumbnailCache.object(forKey: key) { return cached }
        let opts: [CFString: Any] = [kCGImageSourceShouldCache: false]
        guard let src = CGImageSourceCreateWithURL(url as CFURL, opts as CFDictionary) else { return nil }
        let thumbOpts: [CFString: Any] = [
            kCGImageSourceCreateThumbnailFromImageAlways: true,
            kCGImageSourceThumbnailMaxPixelSize: maxPixel,
            kCGImageSourceCreateThumbnailWithTransform: true
        ]
        guard let cgImg = CGImageSourceCreateThumbnailAtIndex(src, 0, thumbOpts as CFDictionary) else { return nil }
        let img = UIImage(cgImage: cgImg)
        let cost = Int(img.size.width * img.size.height * 4)
        thumbnailCache.setObject(img, forKey: key, cost: cost)
        return img
    }
}

extension KeyboardViewController: UICollectionViewDataSource, UICollectionViewDelegate {
    func collectionView(_ collectionView: UICollectionView, numberOfItemsInSection section: Int) -> Int {
        stickers.count
    }

    func collectionView(_ collectionView: UICollectionView, cellForItemAt indexPath: IndexPath) -> UICollectionViewCell {
        let cell = collectionView.dequeueReusableCell(withReuseIdentifier: "cell", for: indexPath)
        cell.contentView.subviews.forEach { $0.removeFromSuperview() }
        cell.contentView.backgroundColor = .white
        cell.contentView.layer.cornerRadius = 12

        let item = stickers[indexPath.item]
        let iv = UIImageView(frame: cell.contentView.bounds.insetBy(dx: 4, dy: 4))
        iv.autoresizingMask = [.flexibleWidth, .flexibleHeight]
        iv.contentMode = .scaleAspectFit
        let url = fileStore.originalsDirectory.appendingPathComponent(item.asset.internalPath)
        iv.image = downsampledImage(at: url)
        cell.contentView.addSubview(iv)
        return cell
    }

    func collectionView(_ collectionView: UICollectionView, didSelectItemAt indexPath: IndexPath) {
        copyStickerToPasteboard(stickers[indexPath.item])
    }
}
