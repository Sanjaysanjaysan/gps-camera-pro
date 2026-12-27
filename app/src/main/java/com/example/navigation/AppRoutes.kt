package com.example.navigation

object AppRoutes {
    const val ROUTE_SPLASH = "splash"
    const val ROUTE_ONBOARDING = "onboarding"
    const val ROUTE_PERMISSIONS = "permissions"
    const val ROUTE_CAMERA = "camera"
    const val ROUTE_GALLERY = "gallery"
    const val ROUTE_PROJECTS = "projects"
    const val ROUTE_SETTINGS = "settings"
    const val ROUTE_PHOTO_PREVIEW = "photo_preview/{photoId}"
    const val ROUTE_PHOTO_DETAIL = "photo_detail/{photoId}"
    const val ROUTE_STAMP_CUSTOMIZATION = "stamp_customization"
    const val ROUTE_PRIVACY_POLICY = "privacy_policy"
    const val ROUTE_ABOUT = "about"

    fun photoPreview(photoId: Long): String = "photo_preview/$photoId"
    fun photoDetail(photoId: Long): String = "photo_detail/$photoId"
}
