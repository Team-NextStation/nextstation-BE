package com.cotato.nextstation.domain.station.entity;

import com.cotato.nextstation.global.entity.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "line")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Line extends BaseEntity {

    @Column(nullable = false, unique = true)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, unique = true)
    private LineCode code;

    @Column(name = "icon_image_url")
    private String iconImageUrl;

    @Column(name = "disabled_stamp_image_url")
    private String disabledStampImageUrl;

    // 배지에 표시할 축약 이름. 1~9호선은 숫자("2"), 그 외는 짧은 이름("신분당", "경의" 등).
    @Column(name = "badge_label")
    private String badgeLabel;
    
    @Column(name = "dark_color")
    private String darkColor;

    @Column(name = "light_color")
    private String lightColor;

    public static Line of(LineCode code) {
        return new Line(code);
    }

    private Line(LineCode code) {
        this.name = code.getDisplayName();
        this.code = code;
    }

    public void assignDisplayInfo(String iconImageUrl, String disabledStampImageUrl, String badgeLabel,
                                   String darkColor, String lightColor) {
        this.iconImageUrl = iconImageUrl;
        this.disabledStampImageUrl = disabledStampImageUrl;
        this.badgeLabel = badgeLabel;
        this.darkColor = darkColor;
        this.lightColor = lightColor;
    }
}
