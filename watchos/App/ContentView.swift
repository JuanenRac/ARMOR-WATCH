// ARMOR-WATCH - watchos/App/ContentView.swift
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
import ArmorWatchCore
import SwiftUI

private func colour(_ severity: Severity) -> Color {
    switch severity {
    case .critical: return Color(red: 0.93, green: 0.42, blue: 0.50)
    case .warning: return Color(red: 0.95, green: 0.73, blue: 0.33)
    case .info: return Color(red: 0.22, green: 0.83, blue: 0.90)
    }
}

struct ContentView: View {
    @ObservedObject var model: WatchModel

    var body: some View {
        switch model.screen {
        case .off:
            Message(key: "alerts_off")
        case .quiet:
            ScrollView {
                Message(key: "no_alerts")
                if let solar = model.solar { Solar(summary: solar) }
            }
        case .alerts(let lines):
            List {
                ForEach(lines, id: \.alertId) { line in
                    VStack(spacing: 4) {
                        Text(line.title).font(.headline).foregroundColor(colour(line.severity)).multilineTextAlignment(.center)
                        Text(line.text).font(.footnote).multilineTextAlignment(.center)
                        if line.outcome == false {
                            Text("result_failed").font(.footnote).foregroundColor(colour(.warning)).multilineTextAlignment(.center)
                        }
                        if line.confirmed {
                            Text(LocalizedStringKey(line.outcome == true ? "result_done" : "confirmed")).font(.footnote).foregroundColor(colour(.info))
                        } else if line.canConfirm {
                            Button("confirm") { model.confirm(line.alertId) }
                        }
                    }
                    .frame(maxWidth: .infinity)
                }
                if let solar = model.solar { Solar(summary: solar).frame(maxWidth: .infinity) }
                if model.linkDown {
                    Text("phone_out_of_reach").font(.footnote).foregroundColor(colour(.warning)).multilineTextAlignment(.center)
                }
            }
        }
    }
}

private struct Solar: View {
    let summary: SolarSummary

    var body: some View {
        VStack(spacing: 2) {
            Text(summary.title).font(.headline).foregroundColor(colour(.warning)).multilineTextAlignment(.center)
            Text(summary.text).font(.footnote).multilineTextAlignment(.center)
        }
    }
}

private struct Message: View {
    let key: LocalizedStringKey

    var body: some View {
        Text(key).multilineTextAlignment(.center).padding()
    }
}
