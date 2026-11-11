package host.bisquit.space.refining

import host.bisquit.space.machine.MachineFamily

object RefiningMachines : MachineFamily() {
    val REFINERY = blockEntity("refinery", ::Refinery)
    val FUEL_LOADER = blockEntity("fuel_loader", ::FuelLoader)
    val LIQUEFIER = blockEntity("gas_liquefier", ::GasLiquefier)
    val SYNTHESIZER = blockEntity("methane_synthesizer", ::MethaneSynthesizer)
    val ELECTROLYZER = blockEntity("water_electrolyzer", ::WaterElectrolyzer)
    val TERRAFORMER = blockEntity("terraformer", ::Terraformer)

    val REFINERY_MENU = menu<Refinery>("refinery") {
        slot(0, 38, 51)
        slot(1, 7, 7)
        slot(2, 153, 7)
        playerInventory(86)
    }
    val LOADER_MENU = menu<FuelLoader>("fuel_loader") {
        slot(0, 51, 55)
        slot(1, 7, 12)
        playerInventory(89)
    }
    val LIQUEFIER_MENU = menu<GasLiquefier>("gas_liquefier") {
        slot(0, 34, 50)
        slot(1, 7, 7)
        slot(2, 132, 7)
        slot(3, 153, 7)
        playerInventory(86)
    }
    val SYNTHESIZER_MENU = menu<MethaneSynthesizer>("methane_synthesizer") {
        slot(0, 53, 53)
        slot(1, 7, 7)
        slot(2, 28, 7)
        slot(3, 28, 53)
        slot(4, 153, 7)
        playerInventory(86)
    }
    val ELECTROLYZER_MENU = menu<WaterElectrolyzer>("water_electrolyzer") {
        slot(0, 34, 50)
        slot(1, 7, 7)
        slot(2, 132, 7)
        slot(3, 153, 7)
        playerInventory(86)
    }
    val TERRAFORMER_MENU = menu<Terraformer>("terraformer") {
        slot(0, 25, 19)
        slot(1, 25, 39)
        for (row in 0..2) for (column in 0..3) slot(2 + row * 4 + column, 25 + column * 18, 63 + row * 24)
        playerInventory(155)
    }
}
