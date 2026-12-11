import SwiftUI

/// Same colour list as the web admin picker: name → dot colour.
private let variantColours: [String: UInt32] = [
    "oq": 0xFFFFFF, "qora": 0x222222, "kulrang": 0x9E9E9E, "qizil": 0xE53935, "pushti": 0xF06292, "binafsha": 0x8E24AA,
    "ko'k": 0x1E88E5, "moviy": 0x4FC3F7, "yashil": 0x43A047, "sariq": 0xFDD835, "to'q sariq": 0xFB8C00, "jigarrang": 0x6D4C41, "bej": 0xD7C4A3,
]
func variantColour(_ label: String?) -> Color? {
    guard var k = label?.trimmingCharacters(in: .whitespaces).lowercased() else { return nil }
    for ch in ["‘", "’", "ʻ", "ʼ", "`", "´"] { k = k.replacingOccurrences(of: ch, with: "'") }
    return variantColours[k].map { Color(hex: $0) }
}

/// Product page: "Rang: Moviy" + one button per colour / size; sold-out ones are crossed out and can't be chosen.
struct VariantButtons: View {
    let product: Product
    let onPick: (Int64) -> Void
    var body: some View {
        let list = product.variants
        if list.count > 1 {
            let colours = list.allSatisfy { variantColour($0.variantLabel) != nil }
            VStack(alignment: .leading, spacing: 8) {
                (Text((colours ? L.l("Rang", "Цвет", "Colour") : L.l("Variant", "Вариант", "Variant")) + ": ").foregroundColor(MauiColor.gray)
                 + Text(product.variantLabel ?? "").foregroundColor(MauiColor.title).bold())
                    .font(MauiFont.sf(15))
                FlowLayout(spacing: 8) {
                    ForEach(list) { v in
                        let on = v.id == product.id, soldOut = (v.stockQuantity ?? 0) <= 0
                        Button { Haptics.click(); onPick(v.id) } label: {
                            HStack(spacing: 6) {
                                if let dot = variantColour(v.variantLabel) {
                                    Circle().fill(dot).frame(width: 16, height: 16).overlay(Circle().stroke(Color.black.opacity(0.2), lineWidth: 1)).opacity(soldOut ? 0.4 : 1)
                                }
                                Text(v.variantLabel ?? "").font(MauiFont.sf(14, on ? .bold : .regular))
                                    .foregroundColor(soldOut && !on ? Color(hex: 0x9CA3AF) : MauiColor.title)
                                    .strikethrough(soldOut && !on)
                            }
                            .padding(.horizontal, 12).padding(.vertical, 7)
                            .background(RoundedRectangle(cornerRadius: 10).fill(soldOut && !on ? Color(hex: 0xF7F7F7) : .white))
                            .overlay(RoundedRectangle(cornerRadius: 10).stroke(on ? MauiColor.red : Color(hex: 0xE5E7EB), lineWidth: 2))
                        }
                        .buttonStyle(PressStyle()).disabled(on || soldOut)
                        .accessibilityIdentifier("variant-\(v.variantLabel ?? "")")
                    }
                }
            }
        }
    }
}

/// Simple wrapping row (iOS 16 Layout).
struct FlowLayout: Layout {
    var spacing: CGFloat = 8
    func sizeThatFits(proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) -> CGSize {
        let width = proposal.width ?? .infinity
        var x: CGFloat = 0, y: CGFloat = 0, row: CGFloat = 0, maxX: CGFloat = 0
        for s in subviews {
            let size = s.sizeThatFits(.unspecified)
            if x > 0 && x + size.width > width { x = 0; y += row + spacing; row = 0 }
            x += size.width + spacing; row = max(row, size.height); maxX = max(maxX, x - spacing)
        }
        return CGSize(width: maxX, height: y + row)
    }
    func placeSubviews(in bounds: CGRect, proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) {
        var x = bounds.minX, y = bounds.minY, row: CGFloat = 0
        for s in subviews {
            let size = s.sizeThatFits(.unspecified)
            if x > bounds.minX && x + size.width > bounds.maxX { x = bounds.minX; y += row + spacing; row = 0 }
            s.place(at: CGPoint(x: x, y: y), proposal: ProposedViewSize(size))
            x += size.width + spacing; row = max(row, size.height)
        }
    }
}
