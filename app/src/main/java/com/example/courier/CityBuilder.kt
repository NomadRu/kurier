package com.example.courier

/**
 * Генерация статического города: дороги, тротуары, дома, окна, деревья,
 * фонари и неоновые вывески ресторанов. Возвращает два меша:
 * world — обычная геометрия, neon — светящиеся объекты.
 */
class CityBuilder {

    data class Footprint(val minX: Float, val maxX: Float, val minZ: Float, val maxZ: Float)

    val footprints = ArrayList<Footprint>()
    val restaurants = ArrayList<Pair<Float, Float>>()
    val customers = ArrayList<Pair<Float, Float>>()
    val roadLines = listOf(-84f, -42f, 0f, 42f, 84f)

    data class Result(val world: Mesh, val neon: Mesh)

    private val buildingColors = arrayOf(
        floatArrayOf(0.72f, 0.62f, 0.52f),
        floatArrayOf(0.52f, 0.56f, 0.70f),
        floatArrayOf(0.62f, 0.50f, 0.42f),
        floatArrayOf(0.56f, 0.62f, 0.56f),
        floatArrayOf(0.68f, 0.62f, 0.55f),
        floatArrayOf(0.52f, 0.52f, 0.56f),
        floatArrayOf(0.75f, 0.68f, 0.58f),
        floatArrayOf(0.45f, 0.50f, 0.58f)
    )

    private val sidewalkColor = floatArrayOf(0.52f, 0.52f, 0.56f)
    private val roadColor = floatArrayOf(0.11f, 0.11f, 0.13f)
    private val groundColor = floatArrayOf(0.18f, 0.22f, 0.18f)
    private val windowColor = floatArrayOf(0.28f, 0.32f, 0.38f)
    private val trunkColor = floatArrayOf(0.32f, 0.22f, 0.12f)
    private val leafColor = floatArrayOf(0.20f, 0.42f, 0.18f)
    private val lampColor = floatArrayOf(0.45f, 0.42f, 0.30f)
    private val neonRestaurantColor = floatArrayOf(1.0f, 0.82f, 0.28f)

    fun build(): Result {
        val wb = MeshBuilder()
        val nb = MeshBuilder()

        // Базовая земля
        wb.addFlatPlane(0f, 0f, 220f, 220f, -0.02f, groundColor)

        // Дороги — сетка по осям X и Z
        for (v in roadLines) {
            // Вертикальная дорога (вдоль Z)
            wb.addFlatPlane(v, 0f, Config.ROAD_HALF_WIDTH * 2f, 220f, 0.01f, roadColor)
            // Горизонтальная дорога (вдоль X)
            wb.addFlatPlane(0f, v, 220f, Config.ROAD_HALF_WIDTH * 2f, 0.01f, roadColor)
        }

        // Кварталы (центры между дорогами)
        val blockCenters = listOf(-63f, -21f, 21f, 63f)
        val bldHalf = 12f
        val blockHalf = 15f
        val sw = Config.SIDEWALK_WIDTH

        var restaurantAssigned = 0

        for (bi in blockCenters.indices) {
            val bx = blockCenters[bi]
            for (bj in blockCenters.indices) {
                val bz = blockCenters[bj]

                // Ресторан — первые 4 квартала по определённой схеме
                val isRestaurant = (bi == 0 && bj == 0) || (bi == 1 && bj == 1) ||
                        (bi == 2 && bj == 2) || (bi == 3 && bj == 3) ||
                        (bi == 0 && bj == 3) || (bi == 3 && bj == 0)
                val makeRestaurant = isRestaurant && restaurantAssigned < 4

                // Тротуар — 4 полосы вокруг здания
                wb.addFlatPlane(bx, bz - bldHalf - sw / 2f, blockHalf * 2f, sw, 0.03f, sidewalkColor)
                wb.addFlatPlane(bx, bz + bldHalf + sw / 2f, blockHalf * 2f, sw, 0.03f, sidewalkColor)
                wb.addFlatPlane(bx - bldHalf - sw / 2f, bz, sw, bldHalf * 2f, 0.03f, sidewalkColor)
                wb.addFlatPlane(bx + bldHalf + sw / 2f, bz, sw, bldHalf * 2f, 0.03f, sidewalkColor)

                // Коллизия здания
                footprints.add(Footprint(bx - bldHalf, bx + bldHalf, bz - bldHalf, bz + bldHalf))

                // Высота здания
                val h = Config.BUILDING_MIN_HEIGHT +
                        ((Math.abs((bx * 31 + bz * 17).toInt()) % 14).toFloat())

                val color = if (makeRestaurant) {
                    floatArrayOf(0.85f, 0.55f, 0.25f)
                } else {
                    val idx = (Math.abs((bx * 13 + bz * 7).toInt()) % buildingColors.size)
                    buildingColors[idx]
                }

                wb.addBox(bx, h / 2f, bz, bldHalf * 2f, h, bldHalf * 2f, color)

                // Окна: 2 горизонтальные полосы на каждой стороне (тонкие боксы чуть снаружи стены)
                val winH = 1.1f
                val winY1 = h * 0.32f
                val winY2 = h * 0.62f
                val winLen = bldHalf * 1.7f
                val eps = 0.02f

                wb.addBox(bx, winY1, bz + bldHalf + eps, winLen, winH, 0.03f, windowColor)
                wb.addBox(bx, winY2, bz + bldHalf + eps, winLen, winH, 0.03f, windowColor)
                wb.addBox(bx, winY1, bz - bldHalf - eps, winLen, winH, 0.03f, windowColor)
                wb.addBox(bx, winY2, bz - bldHalf - eps, winLen, winH, 0.03f, windowColor)
                wb.addBox(bx + bldHalf + eps, winY1, bz, 0.03f, winH, winLen, windowColor)
                wb.addBox(bx + bldHalf + eps, winY2, bz, 0.03f, winH, winLen, windowColor)
                wb.addBox(bx - bldHalf - eps, winY1, bz, 0.03f, winH, winLen, windowColor)
                wb.addBox(bx - bldHalf - eps, winY2, bz, 0.03f, winH, winLen, windowColor)

                // Крыша — тёмный бортик
                wb.addBox(bx, h + 0.2f, bz, bldHalf * 2f + 0.5f, 0.4f, bldHalf * 2f + 0.5f,
                    floatArrayOf(0.28f, 0.28f, 0.30f))

                // Ресторан: неоновая вывеска сверху + по бокам
                if (makeRestaurant) {
                    restaurants.add(Pair(bx, bz))
                    nb.addBox(bx, h + 1.2f, bz, bldHalf * 1.6f, 1.0f, bldHalf * 1.6f, neonRestaurantColor)
                    nb.addBox(bx, h + 0.4f, bz + bldHalf + 0.3f, bldHalf * 1.4f, 0.5f, 0.3f, neonRestaurantColor)
                    nb.addBox(bx, h + 0.4f, bz - bldHalf - 0.3f, bldHalf * 1.4f, 0.5f, 0.3f, neonRestaurantColor)
                    nb.addBox(bx + bldHalf + 0.3f, h + 0.4f, bz, 0.3f, 0.5f, bldHalf * 1.4f, neonRestaurantColor)
                    nb.addBox(bx - bldHalf - 0.3f, h + 0.4f, bz, 0.3f, 0.5f, bldHalf * 1.4f, neonRestaurantColor)
                    restaurantAssigned++
                }
            }
        }

        // Клиенты — на тротуарах у края кварталов
        customers.add(Pair(-63f, -49.5f))
        customers.add(Pair(49.5f, -21f))
        customers.add(Pair(-21f, 49.5f))
        customers.add(Pair(-49.5f, 21f))
        customers.add(Pair(21f, -49.5f))
        customers.add(Pair(49.5f, 63f))

        // Деревья вдоль тротуаров
        val treeSpots = listOf(
            Triple(-63f, -77f, 1f), Triple(-21f, -77f, 1f), Triple(21f, -77f, 1f), Triple(63f, -77f, 1f),
            Triple(-63f, 77f, 1f), Triple(-21f, 77f, 1f), Triple(21f, 77f, 1f), Triple(63f, 77f, 1f),
            Triple(-77f, -63f, 1f), Triple(-77f, -21f, 1f), Triple(-77f, 21f, 1f), Triple(-77f, 63f, 1f),
            Triple(77f, -63f, 1f), Triple(77f, -21f, 1f), Triple(77f, 21f, 1f), Triple(77f, 63f, 1f),
            Triple(-33f, -49.5f, 1f), Triple(33f, 49.5f, 1f)
        )
        for ((tx, tz, _) in treeSpots) {
            addTree(wb, tx, tz)
        }

        // Фонари по углам кварталов
        val lampSpots = listOf(
            Pair(-84f, -84f), Pair(-84f, 0f), Pair(-84f, 84f),
            Pair(0f, -84f), Pair(0f, 0f), Pair(0f, 84f),
            Pair(84f, -84f), Pair(84f, 0f), Pair(84f, 84f),
            Pair(-42f, -42f), Pair(-42f, 42f), Pair(42f, -42f), Pair(42f, 42f)
        )
        for ((lx, lz) in lampSpots) {
            addLamp(wb, nb, lx + 6f, lz - 6f)
        }

        return Result(wb.build(), nb.build())
    }

    private fun addTree(wb: MeshBuilder, x: Float, z: Float) {
        wb.addBox(x, 1.6f, z, 0.7f, 3.2f, 0.7f, trunkColor)
        wb.addBox(x, 4.3f, z, 2.6f, 2.2f, 2.6f, leafColor)
        wb.addBox(x, 5.8f, z, 1.8f, 1.4f, 1.8f, leafColor)
    }

    private fun addLamp(wb: MeshBuilder, nb: MeshBuilder, x: Float, z: Float) {
        wb.addBox(x, 2.2f, z, 0.25f, 4.4f, 0.25f, lampColor)
        nb.addBox(x, 4.6f, z, 0.7f, 0.5f, 0.7f, floatArrayOf(1.0f, 0.9f, 0.6f))
    }
}
