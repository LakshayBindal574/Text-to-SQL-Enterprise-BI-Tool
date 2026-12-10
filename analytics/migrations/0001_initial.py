from datetime import date

from django.db import migrations, models
import django.db.models.deletion


def load_sample_data(apps, schema_editor):
    Customer = apps.get_model("analytics", "Customer")
    Order = apps.get_model("analytics", "Order")
    alias = schema_editor.connection.alias

    customers = [
        (1, "Northstar Labs", "North America", date(2024, 1, 15)),
        (2, "Blue River Trading", "Europe", date(2024, 2, 2)),
        (3, "Sakura Retail Group", "APAC", date(2024, 3, 20)),
        (4, "Cedar & Stone", "North America", date(2024, 4, 11)),
        (5, "Meridian Health", "Europe", date(2024, 5, 4)),
    ]
    Customer.objects.using(alias).bulk_create(
        [
            Customer(cust_id=pk, company_name=name, region=region, created_at=created)
            for pk, name, region, created in customers
        ]
    )
    orders = [
        (1001, 1, date(2026, 1, 12), "320.00", "PAID"),
        (1002, 1, date(2026, 2, 8), "275.50", "PAID"),
        (1003, 2, date(2026, 1, 21), "840.00", "PAID"),
        (1004, 2, date(2026, 3, 17), "120.00", "PENDING"),
        (1005, 3, date(2026, 2, 14), "610.25", "PAID"),
        (1006, 3, date(2026, 4, 3), "199.99", "PAID"),
        (1007, 4, date(2026, 3, 22), "145.00", "PAID"),
        (1008, 5, date(2026, 4, 19), "990.00", "PAID"),
        (1009, 5, date(2026, 5, 9), "450.00", "CANCELLED"),
        (1010, 1, date(2026, 5, 18), "180.00", "PAID"),
    ]
    Order.objects.using(alias).bulk_create(
        [
            Order(
                order_id=pk,
                customer_id=customer_id,
                order_date=ordered,
                net_amt=amount,
                status=status,
            )
            for pk, customer_id, ordered, amount, status in orders
        ]
    )


class Migration(migrations.Migration):
    initial = True
    dependencies = []
    operations = [
        migrations.CreateModel(
            name="Customer",
            fields=[
                ("cust_id", models.BigAutoField(primary_key=True, serialize=False)),
                ("company_name", models.CharField(max_length=120)),
                ("region", models.CharField(max_length=40)),
                ("created_at", models.DateField()),
            ],
            options={"db_table": "customers"},
        ),
        migrations.CreateModel(
            name="Order",
            fields=[
                ("order_id", models.BigAutoField(primary_key=True, serialize=False)),
                ("order_date", models.DateField()),
                ("net_amt", models.DecimalField(decimal_places=2, max_digits=12)),
                ("status", models.CharField(max_length=24)),
                (
                    "customer",
                    models.ForeignKey(
                        db_column="cust_id",
                        on_delete=django.db.models.deletion.PROTECT,
                        related_name="orders",
                        to="analytics.customer",
                    ),
                ),
            ],
            options={"db_table": "orders"},
        ),
        migrations.RunPython(load_sample_data, migrations.RunPython.noop),
    ]
