package com.jbs.smartinventory

data class Item(
    var name: String = "",
    var stock: Int = 0,
    var purchases: List<String> = emptyList(),
    var sales: List<String> = emptyList()
)


