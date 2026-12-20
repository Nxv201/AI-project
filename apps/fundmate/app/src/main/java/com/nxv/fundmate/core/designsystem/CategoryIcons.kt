package com.nxv.fundmate.core.designsystem

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.DirectionsBike
import androidx.compose.material.icons.automirrored.rounded.Label
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.Agriculture
import androidx.compose.material.icons.rounded.Apartment
import androidx.compose.material.icons.rounded.BakeryDining
import androidx.compose.material.icons.rounded.BeachAccess
import androidx.compose.material.icons.rounded.Bed
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.BrunchDining
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Cake
import androidx.compose.material.icons.rounded.CarRepair
import androidx.compose.material.icons.rounded.Casino
import androidx.compose.material.icons.rounded.Celebration
import androidx.compose.material.icons.rounded.Chair
import androidx.compose.material.icons.rounded.Checkroom
import androidx.compose.material.icons.rounded.ChildCare
import androidx.compose.material.icons.rounded.ChildFriendly
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Computer
import androidx.compose.material.icons.rounded.Construction
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.CurrencyExchange
import androidx.compose.material.icons.rounded.Diamond
import androidx.compose.material.icons.rounded.DinnerDining
import androidx.compose.material.icons.rounded.DirectionsBoat
import androidx.compose.material.icons.rounded.DirectionsBus
import androidx.compose.material.icons.rounded.DryCleaning
import androidx.compose.material.icons.rounded.Elderly
import androidx.compose.material.icons.rounded.ElectricCar
import androidx.compose.material.icons.rounded.EmojiFoodBeverage
import androidx.compose.material.icons.rounded.Engineering
import androidx.compose.material.icons.rounded.EvStation
import androidx.compose.material.icons.rounded.Face
import androidx.compose.material.icons.rounded.FamilyRestroom
import androidx.compose.material.icons.rounded.Fastfood
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.Flight
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material.icons.rounded.Handshake
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Healing
import androidx.compose.material.icons.rounded.Hiking
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Icecream
import androidx.compose.material.icons.rounded.Iron
import androidx.compose.material.icons.rounded.Kitchen
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.LocalAtm
import androidx.compose.material.icons.rounded.LocalBar
import androidx.compose.material.icons.rounded.LocalCafe
import androidx.compose.material.icons.rounded.LocalDrink
import androidx.compose.material.icons.rounded.LocalGasStation
import androidx.compose.material.icons.rounded.LocalGroceryStore
import androidx.compose.material.icons.rounded.LocalHospital
import androidx.compose.material.icons.rounded.LocalLaundryService
import androidx.compose.material.icons.rounded.LocalMall
import androidx.compose.material.icons.rounded.LocalParking
import androidx.compose.material.icons.rounded.LocalPharmacy
import androidx.compose.material.icons.rounded.LocalPizza
import androidx.compose.material.icons.rounded.LocalTaxi
import androidx.compose.material.icons.rounded.Luggage
import androidx.compose.material.icons.rounded.LunchDining
import androidx.compose.material.icons.rounded.Masks
import androidx.compose.material.icons.rounded.MedicalServices
import androidx.compose.material.icons.rounded.Medication
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Park
import androidx.compose.material.icons.rounded.Pets
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.Pool
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material.icons.rounded.RamenDining
import androidx.compose.material.icons.rounded.Receipt
import androidx.compose.material.icons.rounded.Redeem
import androidx.compose.material.icons.rounded.RequestQuote
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.SelfImprovement
import androidx.compose.material.icons.rounded.Sell
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material.icons.rounded.Spa
import androidx.compose.material.icons.rounded.SportsBasketball
import androidx.compose.material.icons.rounded.SportsSoccer
import androidx.compose.material.icons.rounded.SportsTennis
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material.icons.rounded.Subway
import androidx.compose.material.icons.rounded.TheaterComedy
import androidx.compose.material.icons.rounded.Toys
import androidx.compose.material.icons.rounded.Train
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material.icons.rounded.TwoWheeler
import androidx.compose.material.icons.rounded.Vaccines
import androidx.compose.material.icons.rounded.VolunteerActivism
import androidx.compose.material.icons.rounded.Watch
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.WineBar
import androidx.compose.material.icons.rounded.Work
import androidx.compose.ui.graphics.vector.ImageVector
import com.nxv.fundmate.core.model.CategoryIcon

/** What [this] icon looks like: Material Icons Rounded, like the built-in categories. */
@Suppress("CyclomaticComplexMethod", "LongMethod") // One branch per icon.
val CategoryIcon.vector: ImageVector
    get() = when (this) {
        CategoryIcon.LABEL -> Icons.AutoMirrored.Rounded.Label
        CategoryIcon.COFFEE -> Icons.Rounded.LocalCafe
        CategoryIcon.FAST_FOOD -> Icons.Rounded.Fastfood
        CategoryIcon.BAR -> Icons.Rounded.LocalBar
        CategoryIcon.PIZZA -> Icons.Rounded.LocalPizza
        CategoryIcon.BAKERY -> Icons.Rounded.BakeryDining
        CategoryIcon.NOODLES -> Icons.Rounded.RamenDining
        CategoryIcon.ICE_CREAM -> Icons.Rounded.Icecream
        CategoryIcon.BURGER -> Icons.Rounded.LunchDining
        CategoryIcon.BRUNCH -> Icons.Rounded.BrunchDining
        CategoryIcon.DINNER -> Icons.Rounded.DinnerDining
        CategoryIcon.TEA -> Icons.Rounded.EmojiFoodBeverage
        CategoryIcon.DRINK -> Icons.Rounded.LocalDrink
        CategoryIcon.WINE -> Icons.Rounded.WineBar
        CategoryIcon.CAKE -> Icons.Rounded.Cake
        CategoryIcon.MOTORBIKE -> Icons.Rounded.TwoWheeler
        CategoryIcon.BUS -> Icons.Rounded.DirectionsBus
        CategoryIcon.TAXI -> Icons.Rounded.LocalTaxi
        CategoryIcon.FUEL -> Icons.Rounded.LocalGasStation
        CategoryIcon.FLIGHT -> Icons.Rounded.Flight
        CategoryIcon.TRAIN -> Icons.Rounded.Train
        CategoryIcon.PARKING -> Icons.Rounded.LocalParking
        CategoryIcon.BICYCLE -> Icons.AutoMirrored.Rounded.DirectionsBike
        CategoryIcon.ELECTRIC_CAR -> Icons.Rounded.ElectricCar
        CategoryIcon.SUBWAY -> Icons.Rounded.Subway
        CategoryIcon.BOAT -> Icons.Rounded.DirectionsBoat
        CategoryIcon.CAR_REPAIR -> Icons.Rounded.CarRepair
        CategoryIcon.EV_CHARGING -> Icons.Rounded.EvStation
        CategoryIcon.LUGGAGE -> Icons.Rounded.Luggage
        CategoryIcon.HOME -> Icons.Rounded.Home
        CategoryIcon.APARTMENT -> Icons.Rounded.Apartment
        CategoryIcon.ELECTRICITY -> Icons.Rounded.Bolt
        CategoryIcon.WATER -> Icons.Rounded.WaterDrop
        CategoryIcon.WIFI -> Icons.Rounded.Wifi
        CategoryIcon.PHONE -> Icons.Rounded.Smartphone
        CategoryIcon.TV -> Icons.Rounded.Tv
        CategoryIcon.LAUNDRY -> Icons.Rounded.LocalLaundryService
        CategoryIcon.REPAIR -> Icons.Rounded.Build
        CategoryIcon.FURNITURE -> Icons.Rounded.Chair
        CategoryIcon.BED -> Icons.Rounded.Bed
        CategoryIcon.KITCHEN -> Icons.Rounded.Kitchen
        CategoryIcon.LIGHT -> Icons.Rounded.Lightbulb
        CategoryIcon.CLEANING -> Icons.Rounded.CleaningServices
        CategoryIcon.HOSPITAL -> Icons.Rounded.LocalHospital
        CategoryIcon.PHARMACY -> Icons.Rounded.LocalPharmacy
        CategoryIcon.MEDICINE -> Icons.Rounded.Medication
        CategoryIcon.MEDICAL -> Icons.Rounded.MedicalServices
        CategoryIcon.VACCINE -> Icons.Rounded.Vaccines
        CategoryIcon.HEALING -> Icons.Rounded.Healing
        CategoryIcon.FITNESS -> Icons.Rounded.FitnessCenter
        CategoryIcon.SPA -> Icons.Rounded.Spa
        CategoryIcon.YOGA -> Icons.Rounded.SelfImprovement
        CategoryIcon.MASK -> Icons.Rounded.Masks
        CategoryIcon.GROCERIES -> Icons.Rounded.LocalGroceryStore
        CategoryIcon.CLOTHES -> Icons.Rounded.Checkroom
        CategoryIcon.HAIRCUT -> Icons.Rounded.ContentCut
        CategoryIcon.JEWELRY -> Icons.Rounded.Diamond
        CategoryIcon.WATCH -> Icons.Rounded.Watch
        CategoryIcon.BEAUTY -> Icons.Rounded.Face
        CategoryIcon.STORE -> Icons.Rounded.Storefront
        CategoryIcon.MALL -> Icons.Rounded.LocalMall
        CategoryIcon.VOUCHER -> Icons.Rounded.Redeem
        CategoryIcon.DRY_CLEANING -> Icons.Rounded.DryCleaning
        CategoryIcon.COSMETICS -> Icons.Rounded.Brush
        CategoryIcon.IRONING -> Icons.Rounded.Iron
        CategoryIcon.MOVIE -> Icons.Rounded.Movie
        CategoryIcon.MUSIC -> Icons.Rounded.MusicNote
        CategoryIcon.BADMINTON -> Icons.Rounded.SportsTennis
        CategoryIcon.FOOTBALL -> Icons.Rounded.SportsSoccer
        CategoryIcon.BASKETBALL -> Icons.Rounded.SportsBasketball
        CategoryIcon.PARTY -> Icons.Rounded.Celebration
        CategoryIcon.PARK -> Icons.Rounded.Park
        CategoryIcon.BEACH -> Icons.Rounded.BeachAccess
        CategoryIcon.THEATER -> Icons.Rounded.TheaterComedy
        CategoryIcon.LOTTERY -> Icons.Rounded.Casino
        CategoryIcon.HEADPHONES -> Icons.Rounded.Headphones
        CategoryIcon.CAMERA -> Icons.Rounded.PhotoCamera
        CategoryIcon.HIKING -> Icons.Rounded.Hiking
        CategoryIcon.SWIMMING -> Icons.Rounded.Pool
        CategoryIcon.PETS -> Icons.Rounded.Pets
        CategoryIcon.BABY -> Icons.Rounded.ChildCare
        CategoryIcon.STROLLER -> Icons.Rounded.ChildFriendly
        CategoryIcon.ELDERLY -> Icons.Rounded.Elderly
        CategoryIcon.FAMILY -> Icons.Rounded.FamilyRestroom
        CategoryIcon.TOYS -> Icons.Rounded.Toys
        CategoryIcon.WORK -> Icons.Rounded.Work
        CategoryIcon.SCHOOL -> Icons.Rounded.School
        CategoryIcon.BOOKS -> Icons.AutoMirrored.Rounded.MenuBook
        CategoryIcon.COMPUTER -> Icons.Rounded.Computer
        CategoryIcon.PRINTING -> Icons.Rounded.Print
        CategoryIcon.SCIENCE -> Icons.Rounded.Science
        CategoryIcon.LANGUAGE -> Icons.Rounded.Translate
        CategoryIcon.ENGINEERING -> Icons.Rounded.Engineering
        CategoryIcon.CONSTRUCTION -> Icons.Rounded.Construction
        CategoryIcon.FARMING -> Icons.Rounded.Agriculture
        CategoryIcon.SAVINGS -> Icons.Rounded.Savings
        CategoryIcon.BANK -> Icons.Rounded.AccountBalance
        CategoryIcon.INVESTMENT -> Icons.AutoMirrored.Rounded.TrendingUp
        CategoryIcon.CHARITY -> Icons.Rounded.VolunteerActivism
        CategoryIcon.PRICE_TAG -> Icons.Rounded.Sell
        CategoryIcon.CARD -> Icons.Rounded.CreditCard
        CategoryIcon.EXCHANGE -> Icons.Rounded.CurrencyExchange
        CategoryIcon.RECEIPT -> Icons.Rounded.Receipt
        CategoryIcon.DEAL -> Icons.Rounded.Handshake
        CategoryIcon.LEGAL -> Icons.Rounded.Gavel
        CategoryIcon.INSURANCE -> Icons.Rounded.Shield
        CategoryIcon.QUOTE -> Icons.Rounded.RequestQuote
        CategoryIcon.ATM -> Icons.Rounded.LocalAtm
    }
